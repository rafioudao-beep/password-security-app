package app.controllers;

import app.services.ApiClient;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import app.utils.JsonParsing;
import static app.utils.StyleSetter.*;
import javafx.util.Duration;

public class AnalyzeController {

    @FXML private TextField passwordField;
    @FXML private ProgressBar strengthBar;
    @FXML private Label strengthLabel;
    @FXML private Label errorLabel;
    @FXML private Button analyzeButton;
    @FXML private VBox tipsContainer;
    @FXML private VBox tipsCard;


    @FXML
    private void analyzePassword() {
        String password = passwordField.getText();
        
        if (password.isEmpty()) {
            setErrorStyle(errorLabel, "❌ Veuillez entrer un mot de passe à analyser.");
            strengthBar.setProgress(0);
            strengthLabel.setText("");
            strengthLabel.getStyleClass().removeAll("weak", "medium", "strong");
            return;
        }

        // Désactiver le bouton pendant la requête API
        analyzeButton.setDisable(true);

        // État de chargement
        setLoadingStyle(errorLabel, "⏳ Analyse en cours...");
        strengthLabel.setText("");


        Thread worker = new Thread(() -> {
            try {
                String json = ApiClient.analyzePassword(password);

                // Extraction du score, du niveau et des conseils depuis le JSON
                int score = JsonParsing.extractScore(json);
                String level = JsonParsing.extractLevel(json).toLowerCase();
                String[] tips = JsonParsing.extractTips(json);

                Platform.runLater(() -> {
                    analyzeButton.setDisable(false);

                    switch (level) {
                        case "faible":
                            animateProgress(1 / 3.0, strengthBar);
                            strengthLabel.setText("Faible");
                            break;
                        case "moyen":
                            animateProgress(2 / 3.0, strengthBar);
                            strengthLabel.setText("Moyen");
                            break;
                        case "fort":
                            animateProgress(1.0, strengthBar);
                            strengthLabel.setText("Fort");
                            break;
                        default:
                            showError("❌ Réponse invalide de l'API.");
                            return;
                    }

                    if (score < 0) {
                        showError("❌ Réponse invalide de l'API.");
                        return;
                    }

                    setStrengthStyle(level, strengthBar);
                    setBadgeStyle(level, strengthLabel);
                    errorLabel.setText("");
                    displayTips(tips);
                });

            } catch (ApiClient.ApiException e) {
                Platform.runLater(() -> {
                    analyzeButton.setDisable(false);
                    showError("❌ " + e.getMessage());
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    analyzeButton.setDisable(false);
                    showError("❌ Impossible de joindre l'API Flask.");
                });
                e.printStackTrace();
            }
        });
        worker.setDaemon(true); // ne bloque pas la fermeture de l'application
        worker.start();
    }

    // Réinitialise l'affichage et montre un message d'erreur (à appeler sur le thread JavaFX)
    private void showError(String message) {
        setErrorStyle(errorLabel, message);
        strengthBar.setProgress(0);
        strengthBar.getStyleClass().removeAll("weak", "medium", "strong");
        strengthLabel.setText("");
        strengthLabel.getStyleClass().removeAll("weak", "medium", "strong");
        tipsContainer.getChildren().clear();
        tipsCard.setVisible(false);
    }

    // Méthode pour afficher les conseils d'amélioration du mot de passe
    private void displayTips(String[] tips) {

        tipsContainer.getChildren().clear();

        if (tips == null || tips.length == 0) {
            tipsCard.setVisible(false);
            return;
        }

        for (String tip : tips) {
            Label lbl = new Label("✔ " + tip);
            lbl.getStyleClass().add("tips-label");
            tipsContainer.getChildren().add(lbl);
        }

        // Affiche la carte avec animation
        tipsCard.setOpacity(0);
        tipsCard.setVisible(true);

        FadeTransition ft = new FadeTransition(Duration.millis(800), tipsCard);
        ft.setFromValue(0);
        ft.setToValue(1);
        ft.play();

    }

}

