package app.utils;

import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.util.Duration;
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

    // Style de la barre de progression
    public static void setStrengthStyle(String level, ProgressBar progressBar) {
        progressBar.getStyleClass().removeAll("weak", "medium", "strong");

        switch (level) {
            case "faible":
                progressBar.getStyleClass().add("weak");
                break;
            case "moyen":
                progressBar.getStyleClass().add("medium");
                break;
            case "fort":
                progressBar.getStyleClass().add("strong");
                break;
            default:
                // rien
        }
    }

    // Style des badges (strengthLabel)
    public static void setBadgeStyle(String level, Label label) {

        label.getStyleClass().removeAll("weak", "medium", "strong");
        
        switch (level) {
            case "faible":
                label.getStyleClass().add("weak");
                break;
            case "moyen":
                label.getStyleClass().add("medium");
                break;
            case "fort":
                label.getStyleClass().add("strong");
                break;
            default:
                // rien
        }
        
    }

    // Animation de la barre de progression
    public static void animateProgress(double target, ProgressBar progressBar) {
        double current = progressBar.getProgress();

        Timeline timeline = new Timeline(
            new KeyFrame(Duration.ZERO,
                new KeyValue(progressBar.progressProperty(), current)
            ),
            new KeyFrame(Duration.millis(800),   // durée de l’animation (0.5s)
                new KeyValue(progressBar.progressProperty(), target)
            )
        );

        timeline.play();
    }


}
