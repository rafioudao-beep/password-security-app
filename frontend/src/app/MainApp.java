// package app;

// import app.controllers.MainController;
// import app.ui.MainView;
// import javafx.application.Application;
// import javafx.scene.Scene;
// import javafx.stage.Stage;

// public class MainApp extends Application {

//     @Override
//     public void start(Stage stage) {
//         MainView view = new MainView();
//         view.createView();
//         MainController controller = new MainController(view);

//         Scene scene = new Scene(view.getRoot(), 400, 300);

//         stage.setTitle("Password Security App");
//         stage.setScene(scene);
//         stage.show();
//     }

//     public static void main(String[] args) {
//         launch(args);
//     }
// }


package app;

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

    public static void main(String[] args) {
        launch(args);
    }
}
