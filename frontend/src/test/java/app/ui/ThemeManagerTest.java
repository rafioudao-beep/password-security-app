package app.ui;

import static org.assertj.core.api.Assertions.assertThat;

import app.MainApp;
import app.ui.ThemeManager.Theme;
import java.util.prefs.Preferences;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.scene.text.Font;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;

@ExtendWith(ApplicationExtension.class)
class ThemeManagerTest {

    private Preferences prefs;

    @BeforeEach
    void freshNode() throws Exception {
        prefs = Preferences.userRoot().node("app/password-security-app-test/theme-manager");
        prefs.clear();
    }

    @AfterEach
    void removeNode() throws Exception {
        prefs.removeNode();
    }

    @Test
    void darkByDefault() {
        assertThat(new ThemeManager(prefs).current()).isEqualTo(Theme.DARK);
    }

    @Test
    void unknownStoredValueFallsBackToDark() {
        prefs.put(ThemeManager.KEY, "neon");
        assertThat(new ThemeManager(prefs).current()).isEqualTo(Theme.DARK);
    }

    @Test
    void toggleFlipsAndPersists() {
        Scene scene = new Scene(new Pane());
        assertThat(new ThemeManager(prefs).toggle(scene)).isEqualTo(Theme.LIGHT);
        assertThat(new ThemeManager(prefs).current()).isEqualTo(Theme.LIGHT);
        assertThat(new ThemeManager(prefs).toggle(scene)).isEqualTo(Theme.DARK);
        assertThat(new ThemeManager(prefs).current()).isEqualTo(Theme.DARK);
    }

    @Test
    void applyKeepsExactlyOneThemeStylesheet() {
        Scene scene = new Scene(new Pane());
        ThemeManager themes = new ThemeManager(prefs);
        themes.apply(scene);
        themes.toggle(scene);
        themes.toggle(scene);
        assertThat(scene.getStylesheets())
                .filteredOn(s -> s.contains("theme-"))
                .containsExactly(ThemeManager.stylesheet(Theme.DARK));
        themes.toggle(scene);
        assertThat(scene.getStylesheets())
                .filteredOn(s -> s.contains("theme-"))
                .containsExactly(ThemeManager.stylesheet(Theme.LIGHT));
    }

    @Test
    void toggleStillFlipsWhenPreferencesRejectWrites() throws Exception {
        Preferences broken = Preferences.userRoot().node("app/password-security-app-test/broken");
        broken.removeNode(); // toute lecture ou écriture lève IllegalStateException
        Scene scene = new Scene(new Pane());
        ThemeManager themes = new ThemeManager(broken);
        assertThat(themes.current()).isEqualTo(Theme.DARK);
        assertThat(themes.toggle(scene)).isEqualTo(Theme.LIGHT);
        assertThat(themes.toggle(scene)).isEqualTo(Theme.DARK);
        assertThat(themes.current()).isEqualTo(Theme.DARK);
    }

    @Test
    void unreachablePreferencesStartDark() {
        ThemeManager themes = ThemeManager.fromNode(() -> {
            throw new SecurityException("préférences interdites");
        });
        assertThat(themes.current()).isEqualTo(Theme.DARK);
        assertThat(themes.toggle(new Scene(new Pane()))).isEqualTo(Theme.LIGHT);
    }

    @Test
    void bundledFontsAreLoaded() {
        MainApp.loadFonts();
        assertThat(Font.getFamilies()).contains("IBM Plex Sans", "IBM Plex Sans SmBld", "IBM Plex Sans Medm", "IBM Plex Mono");
    }
}
