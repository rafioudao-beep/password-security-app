package app.ui;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/** Faux serveur API pour les tests d'interface. */
final class FakeApi {

    static final String GENERATE = "/api/v2/generate";
    static final String ANALYZE = "/api/v2/analyze";
    static final String BREACH = "/api/v2/breach";
    /** Jeton attendu, comme celui que l'API reçoit de l'interface. */
    static final String TOKEN = "ui-test-token";
    private static final Reply REFUSED = new Reply(401, "{\"error\":\"Jeton manquant ou invalide.\"}", 0);

    record Reply(int status, String json, long delayMillis) {
    }

    private final HttpServer server;
    private final Map<String, Function<String, Reply>> handlers = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> counts = new ConcurrentHashMap<>();

    FakeApi() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        for (String path : new String[] {GENERATE, ANALYZE, BREACH}) {
            counts.put(path, new AtomicInteger());
            server.createContext(path, exchange -> {
                counts.get(path).incrementAndGet();
                String requestBody = new String(exchange.getRequestBody().readAllBytes(),
                        StandardCharsets.UTF_8);
                boolean authorized = ("Bearer " + TOKEN)
                        .equals(exchange.getRequestHeaders().getFirst("Authorization"));
                Reply reply = !authorized ? REFUSED
                        : handlers.getOrDefault(path, body -> new Reply(500, "{}", 0)).apply(requestBody);
                sleep(reply.delayMillis());
                byte[] body = reply.json().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                try {
                    exchange.sendResponseHeaders(reply.status(), body.length);
                    exchange.getResponseBody().write(body);
                } catch (IOException ignored) {
                    // le client a annulé la requête
                }
                exchange.close();
            });
        }
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void respond(String path, int status, String json) {
        respond(path, status, json, 0);
    }

    void respond(String path, int status, String json, long delayMillis) {
        Reply reply = new Reply(status, json, delayMillis);
        handlers.put(path, body -> reply);
    }

    /** Réponse calculée à partir du corps de la requête. */
    void respondWith(String path, Function<String, Reply> handler) {
        handlers.put(path, handler);
    }

    int requestCount(String path) {
        return counts.get(path).get();
    }

    void stop() {
        server.stop(0);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
