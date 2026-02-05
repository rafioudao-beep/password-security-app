package app.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.*;

public class GenerateController {

    @FXML private TextField lengthField;
    @FXML private TextField passwordField;
    @FXML private TextField errorField;

    @FXML
    private void generatePassword() {
        String lengthText = lengthField.getText();

        // Vérifier si le champ de longueur est vide
        if (lengthText.isEmpty()) {
            errorField.setText("❌ Veuillez entrer la longueur du mot de passe.");
            return;
        }

        try {
            int length = Integer.parseInt(lengthText);

            if (length < 8 || length > 32) {
                errorField.setText("❌ La longueur doit être comprise entre 8 et 32.");;
                return;
            }

            // TEMPORAIRE : plus tard on appellera l'API Flask
            passwordField.setText("Génération via API bientôt 😉");
            errorField.setText("");

        } catch (NumberFormatException ex) {
            errorField.setText("❌ Veuillez entrer un nombre.");
        }
    }

}
