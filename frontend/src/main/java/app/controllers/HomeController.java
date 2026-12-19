package app.controllers;

import app.ui.Icons;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;

public class HomeController {

    @FXML private Button generateTile;
    @FXML private Button analyzeTile;

    private MainLayoutController mainLayoutController;

    @FXML
    private void initialize() {
        ((VBox) generateTile.getGraphic()).getChildren().add(0, Icons.boxed(Icons.key()));
        ((VBox) analyzeTile.getGraphic()).getChildren().add(0, Icons.boxed(Icons.search()));
    }

    public void setMainLayoutController(MainLayoutController controller) {
        this.mainLayoutController = controller;
    }

    @FXML
    public void goToGenerate() {
        if (mainLayoutController != null) {
            mainLayoutController.showGenerate();
        }
    }

    @FXML
    public void goToAnalyze() {
        if (mainLayoutController != null) {
            mainLayoutController.showAnalyze();
        }
    }
}
