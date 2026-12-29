package app.services;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Faux backend lancé dans un processus séparé par {@link BackendProcessTest}. */
public final class FakeBackendMain {

    private FakeBackendMain() {
    }

    public static void main(String[] args) throws Exception {
        String behaviour = args[0];
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        switch (behaviour) {
            case "ready" -> {
                if (readToken(in).isEmpty()) {
                    System.exit(2);
                }
                announce();
                drain(in);
            }
            case "silent" -> {
                readToken(in);
                Thread.sleep(60_000);
            }
            case "exit3" -> System.exit(3);
            case "stubborn" -> {
                readToken(in);
                spawnChild();
                announce();
                drain(in);
                Thread.sleep(60_000); // ignore la fin de stdin
            }
            case "sleep" -> Thread.sleep(60_000);
            default -> throw new IllegalArgumentException(behaviour);
        }
    }

    private static String readToken(BufferedReader in) throws IOException {
        String line = in.readLine();
        return line == null ? "" : line;
    }

    private static void announce() {
        System.out.println("PSA_READY 54321");
        System.out.flush();
    }

    private static void drain(BufferedReader in) throws IOException {
        while (in.read() != -1) {
            // attend la fin de stdin
        }
    }

    private static void spawnChild() throws IOException {
        String java = ProcessHandle.current().info().command().orElseThrow();
        new ProcessBuilder(List.of(java, "-cp", System.getProperty("java.class.path"),
                FakeBackendMain.class.getName(), "sleep"))
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();
    }
}
