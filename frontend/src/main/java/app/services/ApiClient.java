package app.services;

import app.services.dto.AnalyzeResponse;
import app.services.dto.ErrorResponse;
import app.services.dto.GenerateResponse;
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
import java.util.Map;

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

    public GenerateResponse generate(int length)
            throws IOException, InterruptedException, ApiException {
        return post("/generate", Map.of("length", length), GenerateResponse.class);
    }

    public AnalyzeResponse analyze(String password)
            throws IOException, InterruptedException, ApiException {
        return post("/analyze", Map.of("password", password), AnalyzeResponse.class);
    }

    private <T> T post(String path, Map<String, ?> body, Class<T> type)
            throws IOException, InterruptedException, ApiException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(baseUrl.resolve(path))
                .timeout(timeout)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body),
                        StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response =
                http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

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
