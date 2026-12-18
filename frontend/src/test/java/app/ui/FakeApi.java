package app.ui;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Faux serveur API pour les tests d'interface. */
final class FakeApi {

    private record Reply(int status, String json, long delayMillis) {
    }

    private final HttpServer server;
    private final Map<String, Reply> replies = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> counts = new ConcurrentHashMap<>();

    FakeApi() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        for (String path : new String[] {"/generate", "/analyze"}) {
            counts.put(path, new AtomicInteger());
            server.createContext(path, exchange -> {
                counts.get(path).incrementAndGet();
                exchange.getRequestBody().readAllBytes();
                Reply reply = replies.getOrDefault(path, new Reply(500, "{}", 0));
                sleep(reply.delayMillis());
                byte[] body = reply.json().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(reply.status(), body.length);
                exchange.getResponseBody().write(body);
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
        replies.put(path, new Reply(status, json, delayMillis));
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
