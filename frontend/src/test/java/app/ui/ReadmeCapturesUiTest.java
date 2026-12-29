package app.ui;

import static org.testfx.util.WaitForAsyncUtils.waitFor;

import app.services.ApiClient;
import app.services.BackendProcess;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

/**
 * Captures du README, avec la vraie API : {@code ./mvnw test -Dtest=ReadmeCapturesUiTest
 * -Dpsa.readme.captures=true}. Images dans {@code target/readme-captures/}, images du GIF dans
 * {@code target/readme-captures/frames/}. Désactivé par défaut (lent, appelle Have I Been Pwned).
 */
@EnabledIfSystemProperty(named = "psa.readme.captures", matches = "true")
@ExtendWith(ApplicationExtension.class)
class ReadmeCapturesUiTest {

    private static final Path OUT = Path.of("target", "readme-captures");
    private static final String DEMO_PASSWORD = "Azerty1998!";

    private static BackendProcess backend;
    private Stage stage;
    private int frame;

    @BeforeAll
    static void startRealApi() throws Exception {
        Preferences.userRoot().node(System.getProperty("psa.prefs.node")).clear();
        backend = BackendProcess.start(BackendProcess.defaultCommand(), Path.of("../backend"),
                Duration.ofSeconds(60));
        ApiClient.setDefault(CompletableFuture.completedFuture(
                new ApiClient(backend.url(), backend.token(), Duration.ofSeconds(10))));
        Files.createDirectories(OUT.resolve("frames"));
    }

    @AfterAll
    static void stopRealApi() {
        if (backend != null) {
            backend.stop();
        }
    }

    @Start
    void start(Stage stage) throws Exception {
        this.stage = stage;
        UiTestSupport.startMainWindow(stage);
    }

    private void save(Path file) {
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitFor(WaitForAsyncUtils.asyncFx(() -> {
            try {
                var image = stage.getScene().snapshot(null);
                ImageIO.write(SwingFXUtils.fromFXImage(image, null), "png", file.toFile());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }));
    }

    private void frame() {
        save(OUT.resolve("frames").resolve(String.format("%03d.png", frame++)));
    }

    private static void pause(long millis) throws InterruptedException {
        Thread.sleep(millis);
    }

    @Test
    void captureReadmeImages(FxRobot robot) throws Exception {
        frame();
        robot.clickOn("#analyzeBtn");
        frame();
        robot.clickOn("#passwordField");
        for (char c : DEMO_PASSWORD.toCharArray()) {
            robot.write(c);
            pause(450); // anti-rebond de l'analyse
            frame();
        }
        robot.clickOn("#toggleVisibilityButton");
        pause(300);
        frame();
        Label breach = robot.lookup("#breachLabel").queryAs(Label.class);
        waitFor(20, TimeUnit.SECONDS, () -> breach.getText().startsWith("Vu ")
                || breach.getText().startsWith("Absent") || breach.getText().contains("indisponible"));
        pause(300);
        frame();
        save(OUT.resolve("analyze-dark.png"));

        robot.clickOn("#generateBtn").clickOn("#generatebtn");
        pause(1000);
        frame();
        save(OUT.resolve("generate-dark.png"));

        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write(DEMO_PASSWORD);
        pause(1500);
        robot.clickOn("#toggleVisibilityButton");
        robot.clickOn("#themeToggle");
        pause(1500);
        frame();
        save(OUT.resolve("analyze-light.png"));
        robot.clickOn("#themeToggle");
    }
}
