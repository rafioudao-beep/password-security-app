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
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Predicate;

/** Client HTTP de l'API locale de génération et d'analyse. */
public final class ApiClient {

    private static final String DEFAULT_URL = "http://127.0.0.1:5000";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);
    private static final String INVALID_RESPONSE = 
            "L'application ne répond pas correctement. Fermez-la puis relancez-la.";
    // Champs absents ou nuls = réponse invalide (pas de valeur par défaut silencieuse).
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES);

    private static final String STARTING = "Démarrage en cours…";

    private static volatile CompletableFuture<ApiClient> defaultClient;

    private final URI baseUrl;
    private final String token;
    private final Duration timeout;
    private final HttpClient http;

    /** Erreur renvoyée par l'API (ex. 400), avec son message lisible. */
    public static class ApiException extends Exception {
        private static final long serialVersionUID = 1L;

        public ApiException(String message) {
            super(message);
        }
    }

    /** API indisponible pour l'instant : encore en démarrage, ou démarrage échoué. */
    public static class ApiUnavailableException extends Exception {
        private static final long serialVersionUID = 1L;

        public ApiUnavailableException(String message) {
            super(message);
        }
    }

    /**
     * @param token jeton de session envoyé dans l'en-tête {@code Authorization} de chaque requête
     */
    public ApiClient(URI baseUrl, String token, Duration timeout) {
        this.baseUrl = baseUrl;
        this.token = token;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    /** Client partagé, fourni au démarrage de l'application quand elle lance l'API. */
    public static void setDefault(CompletableFuture<ApiClient> client) {
        defaultClient = client;
    }

    /**
     * Client partagé. Sans appel à {@link #setDefault}, il vise l'API désignée par les propriétés
     * système {@code psa.api.url} (par défaut {@value #DEFAULT_URL}) et {@code psa.api.token}.
     *
     * @throws ApiUnavailableException tant que l'API démarre, ou avec la raison de son échec
     */
    public static ApiClient current() throws ApiUnavailableException {
        CompletableFuture<ApiClient> client = defaultClient;
        if (client == null) {
            synchronized (ApiClient.class) {
                client = defaultClient;
                if (client == null) {
                    String url = System.getProperty("psa.api.url", "");
                    if (url.isBlank()) {
                        url = DEFAULT_URL;
                    }
                    String token = System.getProperty("psa.api.token", "");
                    client = CompletableFuture.completedFuture(
                            new ApiClient(URI.create(url), token, DEFAULT_TIMEOUT));
                    defaultClient = client;
                }
            }
        }
        if (!client.isDone()) {
            throw new ApiUnavailableException(STARTING);
        }
        try {
            return client.join();
        } catch (CompletionException | CancellationException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new ApiUnavailableException(cause.getMessage());
        }
    }

    /**
     * Exécute {@code action} quand l'API en cours de démarrage est prête ou a échoué
     * ({@link #current()} donne alors le client ou la raison de l'échec) ; rien si elle n'est pas
     * en démarrage.
     */
    public static void whenReady(Runnable action) {
        CompletableFuture<ApiClient> client = defaultClient;
        if (client != null && !client.isDone()) {
            client.whenComplete((started, error) -> action.run());
        }
    }

    static void resetDefaultForTests() {
        defaultClient = null;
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
                .header("Authorization", "Bearer " + token)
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
        System.err.println("API error without a message: HTTP " + response.statusCode());
        return INVALID_RESPONSE;
    }
}
