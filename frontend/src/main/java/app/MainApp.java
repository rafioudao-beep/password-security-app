package app;

import app.utils.SecureClipboard;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage stage) throws Exception {

        // Charger le layout principal depuis le fichier FXML
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/app/views/main_layout.fxml")
        );
        Parent root = loader.load();

        Scene scene = new Scene(root, 1000, 600);

        // Ajouter la feuille de style CSS
        scene.getStylesheets().add(
                getClass().getResource("/app/styles/main.css").toExternalForm()
        );

        stage.setTitle("Password Security App");
        stage.setScene(scene);
        stage.show();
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
