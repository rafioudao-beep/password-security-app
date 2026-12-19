package app.ui;

import javafx.geometry.Pos;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

/**
 * Icônes au trait dessinées pour l'application, sur une grille de 20 × 20.
 * La couleur et l'épaisseur viennent du thème (classe CSS {@code icon}).
 */
public final class Icons {

    private Icons() {
    }

    private static SVGPath icon(String path) {
        SVGPath svg = new SVGPath();
        svg.setContent(path);
        svg.getStyleClass().add("icon");
        return svg;
    }

    /** Place l'icône dans un carré de 20 × 20 pour que toutes occupent la même place. */
    public static StackPane boxed(SVGPath icon) {
        StackPane box = new StackPane(icon);
        box.setAlignment(Pos.CENTER);
        box.setMinSize(20, 20);
        box.setPrefSize(20, 20);
        box.setMaxSize(20, 20);
        return box;
    }

    public static SVGPath home() {
        return icon("M3 9.5 L10 3.5 L17 9.5 M5 8 V16.5 H15 V8 M8.5 16.5 V12 H11.5 V16.5");
    }

    public static SVGPath key() {
        return icon("M3.5 10 A3.5 3.5 0 1 0 10.5 10 A3.5 3.5 0 1 0 3.5 10 Z M10.5 10 H17.5 M15 10 V13 M17.5 10 V12.5");
    }

    public static SVGPath search() {
        return icon("M3.5 8.5 A5 5 0 1 0 13.5 8.5 A5 5 0 1 0 3.5 8.5 Z M12.2 12.2 L16.5 16.5");
    }

    public static SVGPath shield() {
        return icon("M10 2.5 L16 5 V9.5 C16 13.5 13.4 16.2 10 17.5 C6.6 16.2 4 13.5 4 9.5 V5 Z M7.3 10 L9.2 11.9 L12.8 8.3");
    }

    public static SVGPath lock() {
        return icon("M5 9 H15 V17 H5 Z M7.2 9 V6.5 A2.8 2.8 0 0 1 12.8 6.5 V9 M10 12 V14");
    }

    public static SVGPath sun() {
        return icon("M6.5 10 A3.5 3.5 0 1 0 13.5 10 A3.5 3.5 0 1 0 6.5 10 Z M10 1.8 V3.6 M10 16.4 V18.2 "
                + "M1.8 10 H3.6 M16.4 10 H18.2 M4.2 4.2 L5.5 5.5 M14.5 14.5 L15.8 15.8 M4.2 15.8 L5.5 14.5 "
                + "M14.5 5.5 L15.8 4.2");
    }

    public static SVGPath moon() {
        return icon("M15.5 12.5 A6.5 6.5 0 1 1 7.5 4.5 A5.2 5.2 0 0 0 15.5 12.5 Z");
    }

    public static SVGPath copy() {
        return icon("M7 7 H15.5 V16.5 H7 Z M4.5 13 V3.5 H12.5");
    }

    public static SVGPath alert() {
        return icon("M10 3 L17.5 16.5 H2.5 Z M10 8 V11.5 M10 14 V14.3");
    }
}
