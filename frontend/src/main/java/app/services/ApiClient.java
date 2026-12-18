package app.services;

import app.services.dto.AnalyzeResponse;
import app.services.dto.BreachResponse;
import app.services.dto.ErrorResponse;
import app.services.dto.GenerateResponse;
import app.services.dto.PassphraseOptions;
import app.services.dto.PasswordOptions;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Predicate;

/** Client HTTP de l'API locale de génération et d'analyse. */
public final class ApiClient {

    private static final String DEFAULT_URL = "http://127.0.0.1:5000";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);
    private static final String INVALID_RESPONSE = "Réponse invalide de l'API.";
    // Champs absents ou nuls = réponse invalide (pas de valeur par défaut silencieuse).
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES);

    private static volatile ApiClient defaultClient;

    private final URI baseUrl;
    private final Duration timeout;
    private final HttpClient http;

    /** Erreur renvoyée par l'API (ex. 400), avec son message lisible. */
    public static class ApiException extends Exception {
        private static final long serialVersionUID = 1L;

        public ApiException(String message) {
            super(message);
        }
    }

    public ApiClient(URI baseUrl, Duration timeout) {
        this.baseUrl = baseUrl;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    /** Client partagé ; l'URL peut être changée avec la propriété système {@code psa.api.url}. */
    public static ApiClient getDefault() {
        ApiClient client = defaultClient;
        if (client == null) {
            synchronized (ApiClient.class) {
                client = defaultClient;
                if (client == null) {
                    String url = System.getProperty("psa.api.url", DEFAULT_URL);
                    client = new ApiClient(URI.create(url), DEFAULT_TIMEOUT);
                    defaultClient = client;
                }
            }
        }
        return client;
    }

    public GenerateResponse generatePassword(PasswordOptions options)
            throws IOException, InterruptedException, ApiException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("mode", "password");
        body.put("length", options.length());
        body.put("lowercase", options.lowercase());
        body.put("uppercase", options.uppercase());
        body.put("digits", options.digits());
        body.put("symbols", options.symbols());
        body.put("exclude_ambiguous", options.excludeAmbiguous());
        return post("/api/v2/generate", body, GenerateResponse.class);
    }

    public GenerateResponse generatePassphrase(PassphraseOptions options)
            throws IOException, InterruptedException, ApiException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("mode", "passphrase");
        body.put("words", options.words());
        body.put("separator", options.separator());
        body.put("capitalize", options.capitalize());
        body.put("add_digit", options.addDigit());
        return post("/api/v2/generate", body, GenerateResponse.class);
    }

    /**
     * Analyse le mot de passe sans bloquer le thread appelant. Le futur échoue avec une
     * {@link ApiException} (erreur de l'API ou réponse invalide) ou l'erreur réseau ;
     * {@code cancel(true)} interrompt la requête.
     */
    public CompletableFuture<AnalyzeResponse> analyzeAsync(String password) {
        return postAsync("/api/v2/analyze", password, AnalyzeResponse.class, r -> true);
    }

    /**
     * Vérifie si le mot de passe figure dans des fuites connues (le backend n'envoie que
     * le début de son empreinte SHA-1). Mêmes règles d'erreur et d'annulation que
     * {@link #analyzeAsync(String)}.
     */
    public CompletableFuture<BreachResponse> breachAsync(String password) {
        return postAsync("/api/v2/breach", password, BreachResponse.class,
                BreachResponse::isValid);
    }

    private <T> CompletableFuture<T> postAsync(String path, String password, Class<T> type,
            Predicate<T> valid) {
        HttpRequest request;
        try {
            request = jsonRequest(path, Map.of("password", password));
        } catch (JsonProcessingException e) {
            return CompletableFuture.failedFuture(e);
        }
        CompletableFuture<HttpResponse<String>> sent =
                http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        // Futur ordinaire (et non celui du client HTTP) pour que cancel() le marque annulé.
        CompletableFuture<T> result = new CompletableFuture<>();
        sent.whenComplete((response, error) -> {
            if (error != null) {
                result.completeExceptionally(
                        error instanceof CompletionException && error.getCause() != null
                                ? error.getCause() : error);
                return;
            }
            try {
                T value = parse(response, type);
                if (!valid.test(value)) {
                    throw new ApiException(INVALID_RESPONSE);
                }
                result.complete(value);
            } catch (ApiException e) {
                result.completeExceptionally(e);
            }
        });
        // Annuler le résultat annule aussi l'échange HTTP en cours.
        result.whenComplete((value, error) -> {
            if (result.isCancelled()) {
                sent.cancel(true);
            }
        });
        return result;
    }

    private HttpRequest jsonRequest(String path, Map<String, ?> body) throws JsonProcessingException {
        return HttpRequest.newBuilder()
                .uri(baseUrl.resolve(path))
                .timeout(timeout)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body),
                        StandardCharsets.UTF_8))
                .build();
    }

    private <T> T post(String path, Map<String, ?> body, Class<T> type)
            throws IOException, InterruptedException, ApiException {
        HttpResponse<String> response = http.send(jsonRequest(path, body),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return parse(response, type);
    }

    private static <T> T parse(HttpResponse<String> response, Class<T> type) throws ApiException {
        if (response.statusCode() != 200) {
            throw new ApiException(errorMessage(response));
        }
        try {
            T result = JSON.readValue(response.body(), type);
            if (result == null) {
                throw new ApiException(INVALID_RESPONSE);
            }
            return result;
        } catch (JsonProcessingException e) {
            throw new ApiException(INVALID_RESPONSE);
        }
    }

    private static String errorMessage(HttpResponse<String> response) {
        try {
            ErrorResponse error = JSON.readValue(response.body(), ErrorResponse.class);
            if (error.error() != null) {
                return error.error();
            }
        } catch (JsonProcessingException ignored) {
            // corps non JSON : message générique ci-dessous
        }
        return "Erreur HTTP " + response.statusCode();
    }
}
