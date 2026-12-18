package app.utils;

import javafx.scene.control.Label;

public class StyleSetter {

    // Style de chargement
    public static void setLoadingStyle(Label label, String msg) {
        label.setText(msg);
        label.setStyle("-fx-text-fill: #4caf50;"); // vert pendant latence
    }

    // Style d’erreur
    public static void setErrorStyle(Label label, String msg) {
        label.setText(msg);
        label.setStyle(""); // revient au CSS rouge par défaut
    }
}
