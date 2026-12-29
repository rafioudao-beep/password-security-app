package app.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.services.dto.AnalyzeResponse;
import app.services.dto.BreachResponse;
import app.services.dto.CrackTime;
import app.services.dto.CrackTimes;
import app.services.dto.Feedback;
import app.services.dto.PassphraseOptions;
import app.services.dto.PasswordOptions;
import app.services.dto.PatternMatch;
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
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ApiClientTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final PasswordOptions DEFAULT_OPTIONS =
            new PasswordOptions(16, true, true, true, true, false);

    private static final String SAMPLE_ANALYSIS = "{\"score\":1,\"level\":\"Faible\",\"guesses_log10\":4.5,"
            + "\"crack_times\":{\"online_throttled\":{\"seconds\":1.1e6,\"display\":\"2 semaines\"},"
            + "\"online_unthrottled\":{\"seconds\":3162.3,\"display\":\"53 minutes\"},"
            + "\"offline_slow\":{\"seconds\":3.2,\"display\":\"3 secondes\"},"
            + "\"offline_fast\":{\"seconds\":3.2e-6,\"display\":\"instantané\"}},"
            + "\"matches\":[{\"pattern\":\"dictionary\",\"i\":0,\"j\":7,\"token\":\"password\","
            + "\"label\":\"Mot de passe courant\",\"guesses_log10\":0.3}],"
            + "\"feedback\":{\"warning\":\"Attention\",\"suggestions\":[\"Conseil\"]},\"extra\":1}";

    private HttpServer server;
    private ApiClient client;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        client = new ApiClient(URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                "abc", Duration.ofSeconds(5));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        ApiClient.resetDefaultForTests();
    }

    @Test
    void sendsBearerToken() throws Exception {
        AtomicReference<String> header = new AtomicReference<>();
        server.createContext("/api/v2/generate", exchange -> {
            header.set(exchange.getRequestHeaders().getFirst("Authorization"));
            reply(exchange, 200, "{\"password\":\"x\",\"entropy_bits\":1.0}");
        });
        client.generatePassword(DEFAULT_OPTIONS);
        assertThat(header.get()).isEqualTo("Bearer abc");
    }

    @Test
    void sendsBearerTokenOnAsyncRequests() throws Exception {
        AtomicReference<String> header = new AtomicReference<>();
        server.createContext("/api/v2/analyze", exchange -> {
            header.set(exchange.getRequestHeaders().getFirst("Authorization"));
            reply(exchange, 200, SAMPLE_ANALYSIS);
        });
        client.analyzeAsync("pw").get(5, TimeUnit.SECONDS);
        assertThat(header.get()).isEqualTo("Bearer abc");
    }

    @Test
    void currentWaitsForPendingClient() {
        ApiClient.setDefault(new CompletableFuture<>());
        assertThatThrownBy(ApiClient::current)
                .isInstanceOf(ApiClient.ApiUnavailableException.class)
                .hasMessage("Démarrage en cours…");
    }

    @Test
    void currentReportsStartupFailure() {
        ApiClient.setDefault(CompletableFuture.failedFuture(
                new IllegalStateException("Impossible de lancer l'API : uv est introuvable.")));
        assertThatThrownBy(ApiClient::current)
                .isInstanceOf(ApiClient.ApiUnavailableException.class)
                .hasMessage("Impossible de lancer l'API : uv est introuvable.");
    }

    @Test
    void whenReadyAlsoRunsWhenStartupFails() {
        CompletableFuture<ApiClient> starting = new CompletableFuture<>();
        ApiClient.setDefault(starting);
        java.util.concurrent.atomic.AtomicBoolean ran = new java.util.concurrent.atomic.AtomicBoolean();
        ApiClient.whenReady(() -> ran.set(true));
        starting.completeExceptionally(new IllegalStateException("échec"));
        assertThat(ran).isTrue();
    }

    @Test
    void currentReturnsStartedClient() throws Exception {
        ApiClient.setDefault(CompletableFuture.completedFuture(client));
        assertThat(ApiClient.current()).isSameAs(client);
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
        server.createContext("/api/v2/generate", ex -> reply(ex, 200,
                "{\"password\":\"a{b}\\\"c\\\\d\",\"entropy_bits\":1.0}"));

        assertThat(client.generatePassword(DEFAULT_OPTIONS).password()).isEqualTo("a{b}\"c\\d");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab\\", "a\"b", "é😀ü", "tab\there"})
    void analyzeAsyncSendsPasswordExactly(String password) throws Exception {
        AtomicReference<String> received = new AtomicReference<>();
        server.createContext("/api/v2/analyze", ex -> {
            JsonNode body = JSON.readTree(ex.getRequestBody());
            received.set(body.get("password").asText());
            reply(ex, 200, SAMPLE_ANALYSIS);
        });

        client.analyzeAsync(password).get(5, TimeUnit.SECONDS);

        assertThat(received.get()).isEqualTo(password);
    }

    @Test
    void analyzeAsyncParsesFullResult() throws Exception {
        server.createContext("/api/v2/analyze", ex -> reply(ex, 200, SAMPLE_ANALYSIS));

        AnalyzeResponse response = client.analyzeAsync("x").get(5, TimeUnit.SECONDS);

        assertThat(response).isEqualTo(new AnalyzeResponse(1, "Faible", 4.5,
                new CrackTimes(new CrackTime(1.1e6, "2 semaines"), new CrackTime(3162.3, "53 minutes"),
                        new CrackTime(3.2, "3 secondes"), new CrackTime(3.2e-6, "instantané")),
                List.of(new PatternMatch("dictionary", 0, 7, "password", "Mot de passe courant", 0.3)),
                new Feedback("Attention", List.of("Conseil"))));
    }

    @Test
    void analyzeAsyncApiErrorCompletesWithApiException() {
        server.createContext("/api/v2/analyze", ex -> reply(ex, 400, "{\"error\":\"Message\"}"));

        assertThatThrownBy(() -> client.analyzeAsync("x").get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .cause().isInstanceOf(ApiClient.ApiException.class).hasMessage("Message");
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "null", "{}",
            "{\"score\":1,\"level\":\"Faible\",\"guesses_log10\":1.0,\"matches\":[],"
                    + "\"feedback\":{\"warning\":\"\",\"suggestions\":[]}}",
            "{\"score\":1,\"level\":\"Faible\",\"guesses_log10\":1.0,\"crack_times\":null,"
                    + "\"matches\":[],\"feedback\":{\"warning\":\"\",\"suggestions\":[]}}"})
    void invalidAnalysisBecomesInvalidResponseError(String body) {
        server.createContext("/api/v2/analyze", ex -> reply(ex, 200, body));

        assertThatThrownBy(() -> client.analyzeAsync("x").get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .cause().isInstanceOf(ApiClient.ApiException.class)
                .hasMessage("L'application ne répond pas correctement. Fermez-la puis relancez-la.");
    }

    @Test
    void invalidNestedFieldsBecomeInvalidResponseError() {
        String feedbackNull = SAMPLE_ANALYSIS.replace(
                "{\"warning\":\"Attention\",\"suggestions\":[\"Conseil\"]}", "null");
        String matchesNull = SAMPLE_ANALYSIS.replace(
                SAMPLE_ANALYSIS.substring(SAMPLE_ANALYSIS.indexOf("\"matches\":"),
                        SAMPLE_ANALYSIS.indexOf(",\"feedback\"")), "\"matches\":null");
        AtomicReference<String> current = new AtomicReference<>();
        server.createContext("/api/v2/analyze", ex -> reply(ex, 200, current.get()));
        for (String body : List.of(feedbackNull, matchesNull)) {
            assertThat(body).isNotEqualTo(SAMPLE_ANALYSIS);
            current.set(body);
            assertThatThrownBy(() -> client.analyzeAsync("x").get(5, TimeUnit.SECONDS))
                    .cause().isInstanceOf(ApiClient.ApiException.class);
        }
    }

    @Test
    void cancellingAnalyzeAsyncAbortsRequest() throws Exception {
        CountDownLatch arrived = new CountDownLatch(1);
        server.createContext("/api/v2/analyze", ex -> {
            arrived.countDown();
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            reply(ex, 200, SAMPLE_ANALYSIS);
        });

        CompletableFuture<AnalyzeResponse> future = client.analyzeAsync("x");
        assertThat(arrived.await(5, TimeUnit.SECONDS)).isTrue();
        boolean cancelled = future.cancel(true);

        assertThat(future.isCancelled()).as("cancel=%s state=%s", cancelled, future).isTrue();
        assertThatThrownBy(() -> future.get(1, TimeUnit.SECONDS))
                .isInstanceOf(CancellationException.class);
    }

    @Test
    void apiErrorBecomesApiExceptionWithMessage() {
        server.createContext("/api/v2/generate", ex -> reply(ex, 400,
                "{\"error\":\"'length' doit être compris entre 8 et 128.\"}"));

        assertThatThrownBy(() -> client.generatePassword(DEFAULT_OPTIONS))
                .isInstanceOf(ApiClient.ApiException.class)
                .hasMessage("'length' doit être compris entre 8 et 128.");
    }

    @Test
    void nonJsonErrorBecomesHttpCodeMessage() {
        server.createContext("/api/v2/generate", ex -> reply(ex, 500, "oops"));

        assertThatThrownBy(() -> client.generatePassword(DEFAULT_OPTIONS))
                .isInstanceOf(ApiClient.ApiException.class)
                .hasMessage("L'application ne répond pas correctement. Fermez-la puis relancez-la.");
    }

    @Test
    void timesOutWhenServerHangs() {
        server.createContext("/api/v2/generate", ex -> {
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            reply(ex, 200, "{}");
        });
        ApiClient slowClient = new ApiClient(
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()), "abc",
                Duration.ofMillis(300));

        assertThatThrownBy(() -> slowClient.generatePassword(DEFAULT_OPTIONS))
                .isInstanceOf(HttpTimeoutException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"password\":\"p\"}", "{\"password\":null,\"entropy_bits\":1.0}",
            "{\"password\":\"p\",\"entropy_bits\":null}"})
    void invalidGenerateResponseBecomesInvalidResponseError(String body) {
        server.createContext("/api/v2/generate", ex -> reply(ex, 200, body));

        assertThatThrownBy(() -> client.generatePassword(DEFAULT_OPTIONS))
                .isInstanceOf(ApiClient.ApiException.class)
                .hasMessage("L'application ne répond pas correctement. Fermez-la puis relancez-la.");
    }

    private AtomicReference<JsonNode> captureGenerate() {
        AtomicReference<JsonNode> received = new AtomicReference<>();
        server.createContext("/api/v2/generate", ex -> {
            received.set(JSON.readTree(ex.getRequestBody()));
            reply(ex, 200, "{\"password\":\"p\",\"entropy_bits\":104.9}");
        });
        return received;
    }

    @Test
    void generatePasswordSendsAllOptions() throws Exception {
        AtomicReference<JsonNode> received = captureGenerate();

        client.generatePassword(new PasswordOptions(20, true, false, true, false, true));

        JsonNode body = received.get();
        assertThat(body.get("mode").asText()).isEqualTo("password");
        assertThat(body.get("length").asInt()).isEqualTo(20);
        assertThat(body.get("lowercase").asBoolean()).isTrue();
        assertThat(body.get("uppercase").asBoolean()).isFalse();
        assertThat(body.get("digits").asBoolean()).isTrue();
        assertThat(body.get("symbols").asBoolean()).isFalse();
        assertThat(body.get("exclude_ambiguous").asBoolean()).isTrue();
    }

    @Test
    void generatePassphraseSendsAllOptions() throws Exception {
        AtomicReference<JsonNode> received = captureGenerate();

        client.generatePassphrase(new PassphraseOptions(7, " ", true, true));

        JsonNode body = received.get();
        assertThat(body.get("mode").asText()).isEqualTo("passphrase");
        assertThat(body.get("words").asInt()).isEqualTo(7);
        assertThat(body.get("separator").asText()).isEqualTo(" ");
        assertThat(body.get("capitalize").asBoolean()).isTrue();
        assertThat(body.get("add_digit").asBoolean()).isTrue();
    }

    @Test
    void generateReadsEntropy() throws Exception {
        captureGenerate();

        assertThat(client.generatePassword(DEFAULT_OPTIONS).entropyBits()).isEqualTo(104.9);
    }

    @Test
    void breachAsyncSendsPasswordAndParsesFound() throws Exception {
        AtomicReference<JsonNode> sent = new AtomicReference<>();
        server.createContext("/api/v2/breach", ex -> {
            sent.set(JSON.readTree(ex.getRequestBody()));
            reply(ex, 200, "{\"status\":\"found\",\"count\":42}");
        });

        BreachResponse response = client.breachAsync("pässword").get(5, TimeUnit.SECONDS);

        assertThat(sent.get().get("password").asText()).isEqualTo("pässword");
        assertThat(response.found()).isTrue();
        assertThat(response.count()).isEqualTo(42);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"status\":\"maybe\",\"count\":0}",
        "{\"status\":\"found\",\"count\":-1}",
        "{\"status\":null,\"count\":0}",
        "{\"count\":0}"
    })
    void invalidBreachResponseBecomesApiException(String body) {
        server.createContext("/api/v2/breach", ex -> reply(ex, 200, body));

        assertThatThrownBy(() -> client.breachAsync("x").get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .cause().isInstanceOf(ApiClient.ApiException.class)
                .hasMessage("L'application ne répond pas correctement. Fermez-la puis relancez-la.");
    }

    @Test
    void cancellingBreachAsyncMarksFutureCancelled() throws Exception {
        CountDownLatch arrived = new CountDownLatch(1);
        server.createContext("/api/v2/breach", ex -> {
            arrived.countDown();
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            reply(ex, 200, "{\"status\":\"not_found\",\"count\":0}");
        });

        CompletableFuture<BreachResponse> future = client.breachAsync("x");
        assertThat(arrived.await(5, TimeUnit.SECONDS)).isTrue();
        future.cancel(true);

        assertThat(future.isCancelled()).isTrue();
    }
}
