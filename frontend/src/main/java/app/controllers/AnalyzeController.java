package app.controllers;

import app.services.ApiClient;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import app.services.dto.AnalyzeResponse;
import java.util.List;
import static app.utils.StyleSetter.*;
import javafx.util.Duration;

public class AnalyzeController {

    @FXML private PasswordField passwordField;
    @FXML private TextField visiblePasswordField;
    @FXML private Button toggleVisibilityButton;
    @FXML private ProgressBar strengthBar;
    @FXML private Label strengthLabel;
    @FXML private Label errorLabel;
    @FXML private Button analyzeButton;
    @FXML private VBox tipsContainer;
    @FXML private VBox tipsCard;


    @FXML
    private void initialize() {
        // Les deux champs partagent le même texte ; un seul est visible à la fois.
        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
    }

    @FXML
    private void toggleVisibility() {
        boolean reveal = !visiblePasswordField.isVisible();
        visiblePasswordField.setVisible(reveal);
        passwordField.setVisible(!reveal);
        toggleVisibilityButton.setText(reveal ? "Masquer" : "Afficher");
        toggleVisibilityButton.setAccessibleText(
                reveal ? "Masquer le mot de passe" : "Afficher le mot de passe");
        (reveal ? visiblePasswordField : passwordField).requestFocus();
    }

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
                AnalyzeResponse result = ApiClient.getDefault().analyzeAsync(password).get(); // temporary until the live screen

                int score = result.score();
                String level = result.level() == null ? "" : result.level().toLowerCase();
                List<String> tips = result.feedback().suggestions();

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

            } catch (java.util.concurrent.ExecutionException e) {
                String message = e.getCause() instanceof ApiClient.ApiException api
                        ? api.getMessage() : "Impossible de joindre l'API Flask.";
                Platform.runLater(() -> {
                    analyzeButton.setDisable(false);
                    showError("❌ " + message);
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
    private void displayTips(List<String> tips) {

        tipsContainer.getChildren().clear();

        if (tips.isEmpty()) {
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

