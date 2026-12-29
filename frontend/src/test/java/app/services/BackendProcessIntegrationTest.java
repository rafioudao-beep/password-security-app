package app.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import app.services.dto.AnalyzeResponse;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** Lance la vraie API avec uv ; ignoré si uv n'est pas installé (job frontend de la CI). */
class BackendProcessIntegrationTest {

    private static boolean uvAvailable() {
        String path = System.getenv().getOrDefault("PATH", "");
        for (String dir : path.split(File.pathSeparator)) {
            if (Files.isExecutable(Path.of(dir, "uv")) || Files.isExecutable(Path.of(dir, "uv.exe"))) {
                return true;
            }
        }
        return false;
    }

    @Test
    void realApiStartsAnswersWithTokenAndStops() throws Exception {
        assumeTrue(uvAvailable(), "uv absent");
        BackendProcess backend = BackendProcess.start(BackendProcess.defaultCommand(),
                Path.of("../backend"), Duration.ofSeconds(60));
        ProcessHandle handle = backend.processHandle();
        List<ProcessHandle> tree = handle.descendants().toList();
        try {
            ApiClient client = new ApiClient(backend.url(), backend.token(), Duration.ofSeconds(10));
            AnalyzeResponse result = client.analyzeAsync("azerty1998").get(10, TimeUnit.SECONDS);
            assertThat(result.score()).isBetween(0, 1);

            ApiClient intruder = new ApiClient(backend.url(), "not-the-token", Duration.ofSeconds(10));
            assertThatThrownBy(() -> intruder.analyzeAsync("x").get(10, TimeUnit.SECONDS))
                    .hasRootCauseMessage("Jeton manquant ou invalide.");
        } finally {
            backend.stop();
        }
        Instant end = Instant.now().plusSeconds(5);
        while ((handle.isAlive() || tree.stream().anyMatch(ProcessHandle::isAlive))
                && Instant.now().isBefore(end)) {
            Thread.sleep(50);
        }
        assertThat(handle.isAlive()).isFalse();
        assertThat(tree).noneMatch(ProcessHandle::isAlive);
    }
}
