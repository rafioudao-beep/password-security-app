package app;

import app.services.ApiClient;
import app.services.BackendProcess;
import app.ui.ThemeManager;
import app.utils.SecureClipboard;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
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

    // Le premier « uv run » installe Python et les dépendances : il peut dépasser une minute.
    private static final Duration BACKEND_READY_TIMEOUT = Duration.ofSeconds(120);
    private static final Duration API_TIMEOUT = Duration.ofSeconds(10);

    private volatile BackendProcess backend;
    private volatile boolean stopping;

    @Override
    public void start(Stage stage) throws Exception {
        startBackendUnlessGiven();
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

    /**
     * Lance l'API hors du fil JavaFX, pour que la fenêtre s'affiche tout de suite. Si
     * {@code psa.api.url} est fourni (mode développement), l'API lancée à la main est utilisée.
     */
    private void startBackendUnlessGiven() {
        if (!System.getProperty("psa.api.url", "").isBlank()) {
            return;
        }
        ApiClient.setDefault(CompletableFuture.supplyAsync(() -> {
            try {
                BackendProcess started = BackendProcess.start(BackendProcess.defaultCommand(),
                        BackendProcess.defaultWorkDir(), BACKEND_READY_TIMEOUT);
                backend = started;
                // API arrêtée : plus aucune requête vers son port, qui est libre désormais.
                started.onUnexpectedExit(message ->
                        ApiClient.setDefault(CompletableFuture.failedFuture(new IllegalStateException(message))));
                if (stopping) {
                    started.stop(); // fenêtre fermée pendant le démarrage
                }
                return new ApiClient(started.url(), started.token(), API_TIMEOUT);
            } catch (BackendProcess.BackendException e) {
                throw new CompletionException(new IllegalStateException(e.getMessage()));
            }
        }, runnable -> {
            Thread thread = new Thread(runnable, "psa-backend-start");
            thread.setDaemon(true);
            thread.start();
        }));
    }

    @Override
    public void stop() {
        // Ne laisse pas un mot de passe copié dans le presse-papier après la fermeture.
        SecureClipboard.shared().clearIfUnchanged();
        stopping = true;
        BackendProcess started = backend;
        if (started != null) {
            started.stop();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
