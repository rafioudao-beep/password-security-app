package app.services;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class ApiClient {

    private static final String BASE_URL = "http://localhost:5000";
    private static final HttpClient client = HttpClient.newHttpClient(); // Client HTTP réutilisable

    // Méthode pour générer un mot de passe via l'API
    public static String generatePassword(int length) throws Exception {

        String jsonBody = "{ \"length\": " + length + " }";

        // Construire la requête HTTP POST
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/generate"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        // Envoyer la requête et obtenir la réponse
        HttpResponse<String> response =
                client.send(request, HttpResponse.BodyHandlers.ofString());

        return response.body(); // JSON brut
    }


    // Méthode pour évaluer la sécurité d'un mot de passe via l'API
    public static String analyzePassword(String password) throws Exception {

    String jsonBody = "{ \"password\": \"" + password.replace("\"", "\\\"") + "\" }";

    HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(BASE_URL + "/analyze"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
            .build();

    HttpResponse<String> response =
            client.send(request, HttpResponse.BodyHandlers.ofString());

    return response.body(); // JSON brut
    }

}
