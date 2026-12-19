package app.utils;

import app.ui.Icons;
import javafx.scene.control.Label;

/** États d'un message d'erreur : attente, erreur (avec icône) ou vide. Les couleurs viennent du thème. */
public final class StyleSetter {

    private static final String PENDING = "status-pending";

    private StyleSetter() {
    }

    public static void setLoadingStyle(Label label, String msg) {
        label.setText(msg);
        label.setGraphic(null);
        if (!label.getStyleClass().contains(PENDING)) {
            label.getStyleClass().add(PENDING);
        }
    }

    public static void setErrorStyle(Label label, String msg) {
        label.setText(msg);
        label.setGraphic(Icons.alert());
        label.getStyleClass().remove(PENDING);
    }

    public static void clear(Label label) {
        label.setText("");
        label.setGraphic(null);
        label.getStyleClass().remove(PENDING);
    }
}
