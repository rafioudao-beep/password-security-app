package app.controllers;

import java.io.IOException;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.layout.StackPane;
import javafx.scene.Node;
import javafx.scene.control.Button;

public class MainLayoutController {

    @FXML private StackPane contentPane;
    @FXML private Button homeBtn;
    @FXML private Button generateBtn;
    @FXML private Button analyzeBtn;
    @FXML private Button securityBtn;

    @FXML
    public void initialize() {
        showHome();         // page par défaut  
        setActiveButton(homeBtn);      // bouton actif par défaut
    }

    @FXML
    public void showHome() {
        loadView("/app/views/home.fxml");
        setActiveButton(homeBtn);
    }

    @FXML
    public void showGenerate() {
        loadView("/app/views/generate.fxml");
        setActiveButton(generateBtn);
    }

    @FXML
    public void showAnalyze() {
        loadView("/app/views/analyze.fxml");
        setActiveButton(analyzeBtn);
    }

    @FXML
    public void showSecurity() {
        loadView("/app/views/security.fxml");
        setActiveButton(securityBtn);
    }

    // Méthode utilitaire pour charger une vue FXML dans le contentPane
    private void loadView(String path) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(path));
            Node view = loader.load();
            contentPane.getChildren().setAll(view);

            // Donner accès au MainLayoutController aux pages chargées
            Object controller = loader.getController();

            if (controller instanceof HomeController) {
                ((HomeController) controller).setMainLayoutController(this);
            }
        
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Méthode pour gérer l'état actif des boutons du menu selon la page affichée
    private void setActiveButton(Button activeBtn) {
        homeBtn.getStyleClass().remove("active");
        generateBtn.getStyleClass().remove("active");
        analyzeBtn.getStyleClass().remove("active");
        securityBtn.getStyleClass().remove("active");

        activeBtn.getStyleClass().add("active");
    }

}
