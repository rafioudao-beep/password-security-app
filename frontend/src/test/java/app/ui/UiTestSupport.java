package app.ui;

import app.MainApp;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.embed.swing.SwingFXUtils;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.testfx.api.FxRobot;

/** Démarrage de l'application et captures d'écran pour les tests d'interface. */
final class UiTestSupport {

    private static final Path SCREENSHOTS = Path.of("target", "ui-screenshots");

    private UiTestSupport() {
    }

    /** Charge la fenêtre principale comme {@code MainApp}. */
    static void startMainWindow(Stage stage) throws IOException {
        stage.setScene(MainApp.createScene());
        stage.show();
    }

    /** Enregistre la fenêtre dans {@code target/ui-screenshots/<name>.png}. */
    static void screenshot(FxRobot robot, Stage stage, String name) {
        robot.interact(() -> {
            try {
                Files.createDirectories(SCREENSHOTS);
                var image = stage.getScene().snapshot(null);
                ImageIO.write(SwingFXUtils.fromFXImage(image, null), "png",
                        SCREENSHOTS.resolve(name + ".png").toFile());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
