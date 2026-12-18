package app.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.services.dto.AnalyzeResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ApiClientTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private HttpServer server;
    private ApiClient client;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        client = new ApiClient(URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                Duration.ofSeconds(5));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @Test
    void generateReturnsPasswordWithJsonSpecialCharsIntact() throws Exception {
        server.createContext("/generate", ex -> reply(ex, 200, "{\"password\":\"a{b}\\\"c\\\\d\"}"));

        assertThat(client.generate(16).password()).isEqualTo("a{b}\"c\\d");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab\\", "a\"b", "é😀ü", "tab\there"})
    void analyzeSendsPasswordExactly(String password) throws Exception {
        AtomicReference<String> received = new AtomicReference<>();
        server.createContext("/analyze", ex -> {
            JsonNode body = JSON.readTree(ex.getRequestBody());
            received.set(body.get("password").asText());
            reply(ex, 200, "{\"score\":50,\"level\":\"Moyen\",\"feedback\":[\"x\"]}");
        });

        AnalyzeResponse response = client.analyze(password);

        assertThat(received.get()).isEqualTo(password);
        assertThat(response).isEqualTo(new AnalyzeResponse(50, "Moyen", List.of("x")));
    }

    @Test
    void analyzeIgnoresUnknownFields() throws Exception {
        server.createContext("/analyze", ex -> reply(ex, 200,
                "{\"score\":10,\"level\":\"Faible\",\"feedback\":[],\"extra\":1}"));

        assertThat(client.analyze("x").level()).isEqualTo("Faible");
    }

    @Test
    void apiErrorBecomesApiExceptionWithMessage() {
        server.createContext("/generate", ex -> reply(ex, 400,
                "{\"error\":\"'length' doit être compris entre 8 et 128.\"}"));

        assertThatThrownBy(() -> client.generate(5))
                .isInstanceOf(ApiClient.ApiException.class)
                .hasMessage("'length' doit être compris entre 8 et 128.");
    }

    @Test
    void nonJsonErrorBecomesHttpCodeMessage() {
        server.createContext("/generate", ex -> reply(ex, 500, "oops"));

        assertThatThrownBy(() -> client.generate(16))
                .isInstanceOf(ApiClient.ApiException.class)
                .hasMessage("Erreur HTTP 500");
    }

    @Test
    void timesOutWhenServerHangs() {
        server.createContext("/analyze", ex -> {
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            reply(ex, 200, "{}");
        });
        ApiClient slowClient = new ApiClient(
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()), Duration.ofMillis(300));

        assertThatThrownBy(() -> slowClient.analyze("x")).isInstanceOf(HttpTimeoutException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "null", "{\"level\":\"Fort\",\"feedback\":[]}"})
    void invalidAnalyzeResponseBecomesInvalidResponseError(String body) {
        server.createContext("/analyze", ex -> reply(ex, 200, body));

        assertThatThrownBy(() -> client.analyze("x"))
                .isInstanceOf(ApiClient.ApiException.class)
                .hasMessage("Réponse invalide de l'API.");
    }

    @Test
    void invalidGenerateResponseBecomesInvalidResponseError() {
        server.createContext("/generate", ex -> reply(ex, 200, "{}"));

        assertThatThrownBy(() -> client.generate(16))
                .isInstanceOf(ApiClient.ApiException.class)
                .hasMessage("Réponse invalide de l'API.");
    }
}
