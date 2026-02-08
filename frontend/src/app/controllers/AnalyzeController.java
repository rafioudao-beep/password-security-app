package app.controllers;

import app.services.ApiClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import app.utils.JsonParsing;
import static app.utils.StyleSetter.*;

public class AnalyzeController {

    @FXML private TextField passwordField;
    @FXML private ProgressBar strengthBar;
    @FXML private Label strengthLabel;
    @FXML private Label errorLabel;
    @FXML private Button analyzeButton;
    //@FXML private TextArea tipsArea;


    @FXML
    private void analyzePassword() {
        String password = passwordField.getText();
        
        if (password.isEmpty()) {
            setErrorStyle(errorLabel, "❌ Veuillez entrer un mot de passe à analyser.");
            strengthBar.setProgress(0);
            strengthLabel.setText("");
            return;
        }

        // Désactiver le bouton pendant la requête API
        analyzeButton.setDisable(true);

        // État de chargement
        setLoadingStyle(errorLabel, "⏳ Analyse en cours...");
        strengthBar.setProgress(-1); // indéterminé
        strengthLabel.setText("");


        new Thread(() -> {
            try {
                String json = ApiClient.analyzePassword(password);

                // Extraction du score et du niveau depuis le JSON
                int score = JsonParsing.extractScore(json); 
                String level = JsonParsing.extractLevel(json).toLowerCase();  
                
            
                if (score == -1 || level.equals("Inconnu")) {
                    setErrorStyle(errorLabel, "❌ Réponse invalide de l'API");
                    strengthBar.setProgress(0);
                    strengthLabel.setText("");
                    analyzeButton.setDisable(false);
                    return;
                }

                Platform.runLater(() -> {

                    switch (level) {
                        case "faible":
                            strengthBar.setProgress(1 / 3.0);
                            strengthBar.setStyle("-fx-accent: #e53935;");
                            strengthLabel.setText("Faible");
                            errorLabel.setText("");
                            break;

                        case "moyen":
                            strengthBar.setProgress(2 / 3.0);
                            strengthBar.setStyle("-fx-accent: #ffb300;");
                            strengthLabel.setText("Moyen");
                            errorLabel.setText("");
                            break;

                        case "fort":
                            strengthBar.setProgress(1.0);
                            strengthBar.setStyle("-fx-accent: #4caf50;");
                            strengthLabel.setText("Fort");
                            errorLabel.setText("");
                            break;

                        default:
                            strengthBar.setProgress(0);
                            strengthBar.setStyle("");
                            strengthLabel.setText("Inconnu");
                            break;
                    }

                    errorLabel.setText("");
                    analyzeButton.setDisable(false); // Réactiver le bouton après l'analyse

                });

            } catch (Exception e) {
                Platform.runLater(() -> {
                    setErrorStyle(errorLabel, "❌ Impossible de joindre l'API Flask");
                    strengthBar.setProgress(0);
                    strengthLabel.setText("");
                    analyzeButton.setDisable(false);
                });
                e.printStackTrace();
            }
        }).start();
    }

}

