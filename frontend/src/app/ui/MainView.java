// package app.ui;

// import javafx.geometry.Insets;
// import javafx.scene.control.*;
// import javafx.scene.layout.VBox;


// public class MainView {

//     public TextField lengthField;
//     public Button generateButton;
//     public TextArea resultArea;
//     private VBox root;
    
//     public VBox createView() {
//         Label title = new Label("🔐 Password Generator");

//         Label lengthLabel = new Label("Longueur du mot de passe :");
//         lengthField = new TextField();
//         lengthField.setPromptText("Ex: 12");

//         generateButton = new Button("Générer");

//         resultArea = new TextArea();
//         resultArea.setEditable(false);
//         resultArea.setPromptText("Le mot de passe généré apparaîtra ici...");

//         root = new VBox(10, title, lengthLabel, lengthField, generateButton, resultArea);
//         root.setPadding(new Insets(20));

//         return root;
//     }
    
//     public VBox getRoot() {
//         return root;
//     }

// }

