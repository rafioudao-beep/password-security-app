package app.services;

import app.utils.JsonParsing;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class ApiClient {

    private static final String BASE_URL = "http://127.0.0.1:5000";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .build(); // Client HTTP réutilisable

    /** Erreur renvoyée par l'API (ex. 400), avec son message lisible. */
    public static class ApiException extends Exception {
        private static final long serialVersionUID = 1L;

        public ApiException(String message) {
            super(message);
        }
    }

    // Génère un mot de passe via l'API et renvoie le JSON brut
    public static String generatePassword(int length) throws IOException, InterruptedException, ApiException {
        return post("/generate", "{ \"length\": " + length + " }");
    }

    // Analyse un mot de passe via l'API et renvoie le JSON brut
    public static String analyzePassword(String password) throws IOException, InterruptedException, ApiException {
        return post("/analyze", "{ \"password\": " + JsonParsing.quote(password) + " }");
    }

    private static String post(String path, String jsonBody) throws IOException, InterruptedException, ApiException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            String message = JsonParsing.extractString(response.body(), "error");
            throw new ApiException(message != null ? message : "Erreur HTTP " + response.statusCode());
        }
        return response.body();
    }
}
