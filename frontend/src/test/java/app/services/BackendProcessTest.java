package app.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class BackendProcessTest {

    private static final Path WORK_DIR = Path.of(".");
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private final List<BackendProcess> started = new ArrayList<>();

    @AfterEach
    void stopAll() {
        started.forEach(BackendProcess::stop);
    }

    private static List<String> fake(String behaviour) {
        String java = ProcessHandle.current().info().command().orElseThrow();
        return List.of(java, "-cp", System.getProperty("java.class.path"),
                FakeBackendMain.class.getName(), behaviour);
    }

    private BackendProcess start(String behaviour) throws Exception {
        BackendProcess backend = BackendProcess.start(fake(behaviour), WORK_DIR, TIMEOUT);
        started.add(backend);
        return backend;
    }

    private static void waitUntil(BooleanSupplier condition, Duration limit) throws InterruptedException {
        Instant end = Instant.now().plus(limit);
        while (!condition.getAsBoolean() && Instant.now().isBefore(end)) {
            Thread.sleep(50);
        }
    }

    @Test
    void readsPortAndToken() throws Exception {
        BackendProcess backend = start("ready");
        assertThat(backend.url()).isEqualTo(URI.create("http://127.0.0.1:54321"));
        assertThat(backend.token()).hasSizeGreaterThanOrEqualTo(43).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void eachLaunchDrawsANewToken() throws Exception {
        assertThat(start("ready").token()).isNotEqualTo(start("ready").token());
    }

    @Test
    void tokenIsNotOnCommandLine() throws Exception {
        BackendProcess backend = start("ready");
        String[] arguments = backend.processHandle().info().arguments().orElse(new String[0]);
        assertThat(arguments).doesNotContain(backend.token());
        assertThat(String.join(" ", arguments)).doesNotContain(backend.token());
    }

    @Test
    void timeoutGivesClearMessage() {
        assertThatThrownBy(() -> BackendProcess.start(fake("silent"), WORK_DIR, Duration.ofSeconds(1)))
                .isInstanceOf(BackendProcess.BackendException.class)
                .hasMessage("L'application met trop de temps à démarrer. Fermez-la puis relancez-la.");
    }

    @Test
    void earlyExitGivesClearMessage() {
        assertThatThrownBy(() -> BackendProcess.start(fake("exit3"), WORK_DIR, TIMEOUT))
                .isInstanceOf(BackendProcess.BackendException.class)
                .hasMessage("L'application a rencontré un problème. Fermez-la puis relancez-la.");
    }

    @Test
    void uvMissingGivesClearMessage() {
        assertThatThrownBy(() -> BackendProcess.start(List.of("uv-psa-missing-xyz"), WORK_DIR, TIMEOUT))
                .isInstanceOf(BackendProcess.BackendException.class)
                .hasMessage("Impossible de lancer un composant de l'application : uv-psa-missing-xyz.");
    }

    @Test
    void defaultCommandUsesLockedDependenciesInManagedMode() {
        assertThat(BackendProcess.defaultCommand())
                .containsExactly("uv", "run", "--locked", "--project", ".", "python", "-m", "app.main", "--managed");
    }

    @Test
    void unexpectedExitIsReported() throws Exception {
        BackendProcess backend = start("ready");
        java.util.concurrent.CompletableFuture<String> reported = new java.util.concurrent.CompletableFuture<>();
        backend.onUnexpectedExit(reported::complete);
        backend.processHandle().destroyForcibly();
        assertThat(reported.get(5, java.util.concurrent.TimeUnit.SECONDS))
                .isEqualTo("L'application a rencontré un problème. Fermez-la puis relancez-la.");
    }

    @Test
    void normalStopIsNotReportedAsUnexpected() throws Exception {
        BackendProcess backend = start("ready");
        java.util.concurrent.CompletableFuture<String> reported = new java.util.concurrent.CompletableFuture<>();
        backend.onUnexpectedExit(reported::complete);
        ProcessHandle handle = backend.processHandle();
        backend.stop();
        waitUntil(() -> !handle.isAlive(), Duration.ofSeconds(3));
        Thread.sleep(300);
        assertThat(reported).isNotDone();
    }

    @Test
    void stopEndsProcessOnStdinClose() throws Exception {
        BackendProcess backend = start("ready");
        ProcessHandle handle = backend.processHandle();
        backend.stop();
        waitUntil(() -> !handle.isAlive(), Duration.ofSeconds(3));
        assertThat(handle.isAlive()).isFalse();
    }

    @Test
    void stopKillsStubbornProcessTree() throws Exception {
        BackendProcess backend = start("stubborn");
        ProcessHandle handle = backend.processHandle();
        waitUntil(() -> handle.descendants().findAny().isPresent(), Duration.ofSeconds(5));
        List<ProcessHandle> children = handle.descendants().toList();
        assertThat(children).isNotEmpty();

        backend.stop();
        waitUntil(() -> !handle.isAlive() && children.stream().noneMatch(ProcessHandle::isAlive),
                Duration.ofSeconds(5));
        assertThat(handle.isAlive()).isFalse();
        assertThat(children).noneMatch(ProcessHandle::isAlive);
    }
}
