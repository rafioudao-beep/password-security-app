package app;

import app.controllers.MainController;
import app.ui.MainView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage stage) {
        MainView view = new MainView();
        view.createView();
        MainController controller = new MainController(view);

        Scene scene = new Scene(view.getRoot(), 400, 300);

        stage.setTitle("Password Security App");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
