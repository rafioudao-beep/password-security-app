package app.ui;

import java.util.Objects;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javafx.scene.Scene;

/** Thème clair ou sombre, mémorisé d'un lancement à l'autre. */
public final class ThemeManager {

    /** Les deux thèmes ; le sombre est celui par défaut. */
    public enum Theme { DARK, LIGHT }

    static final String KEY = "theme";
    private static final String DEFAULT_NODE = "app/password-security-app";
    private static ThemeManager shared;

    private final Preferences prefs;

    public ThemeManager(Preferences prefs) {
        this.prefs = Objects.requireNonNull(prefs);
    }

    /** Gestionnaire de l'application ; les tests choisissent un autre nœud avec {@code psa.prefs.node}. */
    public static synchronized ThemeManager shared() {
        if (shared == null) {
            String node = System.getProperty("psa.prefs.node", DEFAULT_NODE);
            shared = new ThemeManager(Preferences.userRoot().node(node));
        }
        return shared;
    }

    public static String stylesheet(Theme theme) {
        String name = theme == Theme.LIGHT ? "theme-light.css" : "theme-dark.css";
        return ThemeManager.class.getResource("/app/styles/" + name).toExternalForm();
    }

    /** Thème enregistré, ou le sombre si rien n'est lisible. */
    public Theme current() {
        try {
            return Theme.valueOf(prefs.get(KEY, Theme.DARK.name()));
        } catch (RuntimeException e) { // valeur inconnue ou préférences inaccessibles
            return Theme.DARK;
        }
    }

    /** Remplace la feuille de thème de la scène par celle du thème courant. */
    public void apply(Scene scene) {
        scene.getStylesheets().removeAll(stylesheet(Theme.DARK), stylesheet(Theme.LIGHT));
        scene.getStylesheets().add(stylesheet(current()));
    }

    /** Passe à l'autre thème, l'enregistre et l'applique ; renvoie le nouveau thème. */
    public Theme toggle(Scene scene) {
        Theme next = current() == Theme.DARK ? Theme.LIGHT : Theme.DARK;
        try {
            prefs.put(KEY, next.name());
            prefs.flush();
        } catch (BackingStoreException | RuntimeException e) {
            // Préférences indisponibles : le thème change quand même pour cette session.
        }
        scene.getStylesheets().removeAll(stylesheet(Theme.DARK), stylesheet(Theme.LIGHT));
        scene.getStylesheets().add(stylesheet(next));
        return next;
    }
}
