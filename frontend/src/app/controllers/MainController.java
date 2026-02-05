// package app.controllers;

// import app.ui.MainView;

// public class MainController {
    
//     private final MainView view;

//     // Constructeur qui initialise la vue et les événements
//     public MainController(MainView view) {
//         this.view = view;
//         initEvents();
//     }

//     private void initEvents() {
//         view.generateButton.setOnAction(e -> generatePassword());
//     }


//     // Méthode appelée au clic du bouton
//     private void generatePassword() {
//         String lengthText = view.lengthField.getText();

//         // Verifier si le champ de longueur est vide
//         if (lengthText.isEmpty()) {
//             view.resultArea.setText("❌ Veuillez entrer la longueur du mot de passe.");
//             return;
//         }


//         try {

//             int length = Integer.parseInt(lengthText);

//             if (length < 8 || length > 32) {
//                 view.resultArea.setText("❌ La longueur doit être comprise entre 8 et 32.");
//                 return;
//             }

//             // TEMPORAIRE : plus tard on appellera l'API Flask
//             view.resultArea.setText("Longueur demandée: " + length + "\n(Génération via API bientôt 😉)");

//         } 
        
//         catch (NumberFormatException ex) {
//             view.resultArea.setText("❌ Veuillez entrer un nombre.");
//         }
//     }

// }
