package app.controllers;

import app.services.ApiClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import static app.utils.StyleSetter.*;

public class GenerateController {

    @FXML private TextField lengthField;
    @FXML private TextField passwordField;
    @FXML private Label errorlabel;


    @FXML
    private void generatePassword() {
        String lengthText = lengthField.getText();

        // Vérifier si le champ de longueur est vide
        if (lengthText.isEmpty()) {
            setErrorStyle(errorlabel, "❌ Veuillez entrer la longueur du mot de passe.");
            return;
        }

        int length; 

        // Validation utilisateur (UI / synchro)
        try {

            length = Integer.parseInt(lengthText);

            if (length < 12 || length > 32) {
                setErrorStyle(errorlabel, "❌ La longueur doit être comprise entre 12 et 32.");
                return;
            }

        } catch (NumberFormatException e) {
            setErrorStyle(errorlabel, "❌ Veuillez entrer un nombre.");
            return;
        }


        // Feedback utilisateur
        setLoadingStyle(errorlabel, "⏳ Génération en cours...");
        passwordField.clear();


         // Appel API dans un thread (pour ne pas bloquer l’UI)
        new Thread(() -> {
            try {
                String json = ApiClient.generatePassword(length);

                // Extraction simple du mot de passe depuis le JSON
                String password = json
                        .replace("{", "")
                        .replace("}", "")
                        .replace("\"password\":", "")
                        .replace("\"", "")
                        .trim();

                Platform.runLater(() -> {
                    passwordField.setText(password);
                    errorlabel.setText("");
                });

            } catch (Exception e) {
                Platform.runLater(() -> 
                    setErrorStyle(errorlabel, "❌ Impossible de joindre l'API Flask.")
                );
                e.printStackTrace();
            }
        }).start();

    }


}
