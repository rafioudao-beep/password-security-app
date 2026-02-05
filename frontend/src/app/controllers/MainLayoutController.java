package app.controllers;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.layout.StackPane;
import javafx.scene.Node;

public class MainLayoutController {

    @FXML
    private StackPane contentPane;

    @FXML
    public void initialize() {
        showHome();         // page par défaut
    }

    @FXML
    private void showHome() {
        loadView("/app/views/home.fxml");
    }

    @FXML
    private void showGenerate() {
        loadView("/app/views/generate.fxml");
    }

    @FXML
    private void showAnalyze() {
        loadView("/app/views/analyze.fxml");
    }


    // Méthode utilitaire pour charger une vue FXML dans le contentPane
    private void loadView(String path) {
        try {
            Node view = FXMLLoader.load(getClass().getResource(path));
            contentPane.getChildren().setAll(view);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
