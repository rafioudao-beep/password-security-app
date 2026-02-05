package app.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.*;

public class AnalyzeController {

    @FXML private TextField passwordField;
    @FXML private ProgressBar strengthBar;
    @FXML private Label strengthLabel;
    @FXML private Label errorLabel;
    //@FXML private TextArea tipsArea;

    // @FXML
    // public void initialize() {
    //     // Mise à jour en temps réel de la force du mot de passe
    //     passwordField.textProperty().addListener((obs, oldText, newText) -> {
    //         updateStrength(newText);
    //     });
    // }

    @FXML
    private void analyzePassword() {
        String password = passwordField.getText();
        
        if (password.isEmpty()) {
            errorLabel.setText("❌ Veuillez entrer un mot de passe à analyser.");
            strengthBar.setProgress(0);
            strengthLabel.setText("");
            return;
        }

        try {

            // TEMPORAIRE : plus tard on appellera l'API Flask pour une analyse approfondie

        } catch (Exception e) {
            // tipsArea.setText("❌ Erreur lors de l'analyse du mot de passe.");
            // e.printStackTrace();
        }

    }


    // private void updateStrength(String password) {
    //     int score = 0;

    //     if (password.length() >= 8) score += 1;
    //     if (password.matches(".*[A-Z].*")) score += 1;
    //     if (password.matches(".*[a-z].*")) score += 1;
    //     if (password.matches(".*\\d.*")) score += 1;
    //     if (password.matches(".*[!@#$%^&*()\\-_=+\\[\\]{};:,.<>?].*")) score += 1;

    //     double progress = score / 5.0;
    //     strengthBar.setProgress(progress);

    //     if (score <= 2) {
    //         strengthLabel.setText("Faible");
    //         tipsLabel.setText("Utilisez au moins 8 caractères, mélangez majuscules, minuscules, chiffres et symboles.");
    //     } else if (score == 3 || score == 4) {
    //         strengthLabel.setText("Moyen");
    //         tipsLabel.setText("Vous pouvez encore renforcer votre mot de passe.");
    //     } else {
    //         strengthLabel.setText("Fort");
    //         tipsLabel.setText("Super ! Votre mot de passe est robuste.");
    //     }
    
}

