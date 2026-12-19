package app.ui;

import java.util.Objects;
import java.util.function.Supplier;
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

    private final Preferences prefs; // null : préférences inaccessibles, thème gardé en mémoire
    private Theme active;

    public ThemeManager(Preferences prefs) {
        this.prefs = Objects.requireNonNull(prefs);
        this.active = read();
    }

    private ThemeManager() {
        this.prefs = null;
        this.active = Theme.DARK;
    }

    /** Gestionnaire de l'application ; les tests choisissent un autre nœud avec {@code psa.prefs.node}. */
    public static synchronized ThemeManager shared() {
        if (shared == null) {
            String node = System.getProperty("psa.prefs.node", DEFAULT_NODE);
            shared = fromNode(() -> Preferences.userRoot().node(node));
        }
        return shared;
    }

    /** Gestionnaire sur le nœud fourni, ou en mémoire seulement si le nœud est inaccessible. */
    static ThemeManager fromNode(Supplier<Preferences> node) {
        try {
            return new ThemeManager(node.get());
        } catch (RuntimeException e) { // SecurityException, nœud supprimé, etc.
            return new ThemeManager();
        }
    }

    public static String stylesheet(Theme theme) {
        String name = theme == Theme.LIGHT ? "theme-light.css" : "theme-dark.css";
        return ThemeManager.class.getResource("/app/styles/" + name).toExternalForm();
    }

    /** Thème en cours : celui enregistré au lancement, puis celui choisi. */
    public Theme current() {
        return active;
    }

    private Theme read() {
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
        Theme next = active == Theme.DARK ? Theme.LIGHT : Theme.DARK;
        active = next;
        if (prefs != null) {
            try {
                prefs.put(KEY, next.name());
                prefs.flush();
            } catch (BackingStoreException | RuntimeException e) {
                // Préférences indisponibles : le thème change quand même pour cette session.
            }
        }
        scene.getStylesheets().removeAll(stylesheet(Theme.DARK), stylesheet(Theme.LIGHT));
        scene.getStylesheets().add(stylesheet(next));
        return next;
    }
}
