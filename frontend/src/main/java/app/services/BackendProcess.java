package app.services;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * API locale lancée par l'interface.
 *
 * <p>Le jeton de session est tiré au hasard à chaque lancement et transmis sur l'entrée standard
 * de l'API : ni en argument (visible de tous dans la liste des processus), ni en variable
 * d'environnement (héritée par les processus enfants, affichée par les outils d'inspection). L'API annonce son port sur la sortie standard
 * et s'arrête quand son entrée standard se ferme, y compris si l'interface plante.
 */
public final class BackendProcess {

    private static final Pattern READY = Pattern.compile("PSA_READY (\\d{1,5})");
    private static final long STOP_GRACE_SECONDS = 3;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String TOO_SLOW =
            "L'application met trop de temps à démarrer. Fermez-la puis relancez-la.";
    private static final String STOPPED =
            "L'application a rencontré un problème. Fermez-la puis relancez-la.";

    /** Échec du lancement, avec un message lisible par l'utilisateur. */
    public static class BackendException extends Exception {
        private static final long serialVersionUID = 1L;

        public BackendException(String message) {
            super(message);
        }
    }

    private final Process process;
    private final Writer stdin;
    private final URI url;
    private final String token;
    private volatile boolean stopping;

    private BackendProcess(Process process, Writer stdin, int port, String token) {
        this.process = process;
        this.stdin = stdin;
        this.url = URI.create("http://127.0.0.1:" + port);
        this.token = token;
    }

    /**
     * Commande de lancement de l'API, à exécuter dans le dossier {@link #defaultWorkDir()}.
     * {@code --locked} : seules les versions figées dans {@code uv.lock} peuvent être installées.
     */
    public static List<String> defaultCommand() {
        return List.of("uv", "run", "--locked", "--project", ".", "python", "-m", "app.main", "--managed");
    }

    /** Dossier du backend : propriété {@code psa.backend.dir}, par défaut {@code ../backend}. */
    public static Path defaultWorkDir() {
        String dir = System.getProperty("psa.backend.dir", "");
        return Path.of(dir.isBlank() ? "../backend" : dir);
    }

    /** Lance l'API et attend qu'elle annonce son port. */
    public static BackendProcess start(List<String> command, Path workDir, Duration readyTimeout)
            throws BackendException {
        if (!Files.isDirectory(workDir)) {
            log("backend folder not found: " + workDir.toAbsolutePath().normalize());
            throw new BackendException("Il manque des fichiers pour démarrer l'application.");
        }
        String token = newToken();
        Process process;
        try {
            process = new ProcessBuilder(command).directory(workDir.toFile()).start();
        } catch (IOException e) {
            log(e.getMessage());
            throw new BackendException(
                    "Impossible de lancer un composant de l'application : " + command.get(0) + ".");
        }
        drain(process.getErrorStream(), System.err, "psa-backend-stderr");
        CompletableFuture<Integer> port = readPort(process.getInputStream());
        Writer stdin = new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8);
        try {
            stdin.write(token + "\n");
            stdin.flush();
        } catch (IOException e) {
            // l'API est déjà arrêtée : la lecture du port le signale ci-dessous
        }
        try {
            Integer announced = port.get(readyTimeout.toMillis(), TimeUnit.MILLISECONDS);
            if (announced == null) {
                throw new BackendException(earlyExit(process));
            }
            return new BackendProcess(process, stdin, announced, token);
        } catch (TimeoutException e) {
            kill(process, List.of());
            log("API not ready after " + readyTimeout.toSeconds() + " s");
            throw new BackendException(TOO_SLOW);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            kill(process, List.of());
            throw new BackendException("Démarrage interrompu.");
        } catch (ExecutionException e) {
            kill(process, List.of());
            throw new BackendException(earlyExit(process));
        } catch (BackendException e) {
            kill(process, List.of());
            throw e;
        }
    }

    public URI url() {
        return url;
    }

    public String token() {
        return token;
    }

    /**
     * Appelle {@code handler} avec un message lisible si l'API s'arrête sans que {@link #stop()}
     * l'ait demandé. Le jeton n'authentifie que l'interface : une fois l'API arrêtée, son port est
     * libre et un autre programme pourrait l'occuper, il ne faut donc plus rien y envoyer.
     */
    public void onUnexpectedExit(Consumer<String> handler) {
        process.onExit().thenAccept(exited -> {
            if (!stopping) {
                log("API stopped unexpectedly, exit code " + exited.exitValue());
                handler.accept(STOPPED);
            }
        });
    }

    /** Processus lancé (le lanceur {@code uv}, parent de Python). */
    public ProcessHandle processHandle() {
        return process.toHandle();
    }

    /**
     * Ferme l'entrée standard de l'API, lui laisse {@value #STOP_GRACE_SECONDS} s pour s'arrêter,
     * puis arrête de force le processus et ses descendants. Sous Windows, arrêter {@code uv}
     * n'arrête pas forcément le Python qu'il a lancé.
     */
    public void stop() {
        stopping = true;
        List<ProcessHandle> descendants = process.descendants().toList();
        try {
            stdin.close();
        } catch (IOException ignored) {
            // tube déjà fermé : l'API est arrêtée
        }
        try {
            process.waitFor(STOP_GRACE_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        kill(process, descendants);
    }

    private static void kill(Process process, List<ProcessHandle> known) {
        List<ProcessHandle> all = new ArrayList<>(known);
        process.descendants().forEach(all::add);
        all.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
        if (process.isAlive()) {
            process.destroyForcibly();
        }
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Port annoncé, ou {@code null} si la sortie standard se ferme avant l'annonce. */
    private static CompletableFuture<Integer> readPort(InputStream out) {
        CompletableFuture<Integer> port = new CompletableFuture<>();
        Thread reader = new Thread(() -> {
            try (BufferedReader lines =
                    new BufferedReader(new InputStreamReader(out, StandardCharsets.UTF_8))) {
                String line;
                while ((line = lines.readLine()) != null) {
                    Matcher ready = READY.matcher(line.strip());
                    if (!port.isDone() && ready.matches()) {
                        port.complete(Integer.parseInt(ready.group(1)));
                    }
                }
            } catch (IOException ignored) {
                // tube fermé
            }
            port.complete(null);
        }, "psa-backend-stdout");
        reader.setDaemon(true);
        reader.start();
        return port;
    }

    /** Vide un flux en continu pour que le tube ne se remplisse jamais. */
    private static void drain(InputStream from, OutputStream to, String name) {
        Thread pump = new Thread(() -> {
            try {
                from.transferTo(to);
            } catch (IOException ignored) {
                // tube fermé
            }
        }, name);
        pump.setDaemon(true);
        pump.start();
    }

    private static String earlyExit(Process process) {
        log("API stopped during startup, exit code " + exitCode(process));
        return STOPPED;
    }

    /** Détail technique, pour le terminal seulement : l'écran affiche un message simple. */
    private static void log(String detail) {
        System.err.println("psa-backend: " + detail);
    }

    private static int exitCode(Process process) {
        try {
            if (process.waitFor(2, TimeUnit.SECONDS)) {
                return process.exitValue();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return -1;
    }
}
