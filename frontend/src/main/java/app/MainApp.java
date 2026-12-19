package app;

import app.ui.ThemeManager;
import app.utils.SecureClipboard;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import javafx.stage.Stage;

public class MainApp extends Application {

    private static final String[] FONTS = {
        "IBMPlexSans-Regular.ttf", "IBMPlexSans-Medium.ttf",
        "IBMPlexSans-SemiBold.ttf", "IBMPlexMono-Regular.ttf",
    };

    @Override
    public void start(Stage stage) throws Exception {
        stage.setTitle("Password Security App");
        stage.setScene(createScene());
        stage.show();
    }

    /** Fenêtre principale avec polices, feuille de base et thème enregistré (aussi utilisée par les tests). */
    public static Scene createScene() throws IOException {
        loadFonts();
        Parent root = new FXMLLoader(MainApp.class.getResource("/app/views/main_layout.fxml")).load();
        Scene scene = new Scene(root, 1000, 600);
        scene.getStylesheets().add(MainApp.class.getResource("/app/styles/base.css").toExternalForm());
        ThemeManager.shared().apply(scene);
        return scene;
    }

    /** Charge les polices IBM Plex fournies avec l'application. */
    public static void loadFonts() {
        for (String file : FONTS) {
            try (InputStream in = MainApp.class.getResourceAsStream("/app/fonts/" + file)) {
                if (in == null || Font.loadFont(in, 14) == null) {
                    throw new IllegalStateException("Police introuvable : " + file);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    @Override
    public void stop() {
        // Ne laisse pas un mot de passe copié dans le presse-papier après la fermeture.
        SecureClipboard.shared().clearIfUnchanged();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
