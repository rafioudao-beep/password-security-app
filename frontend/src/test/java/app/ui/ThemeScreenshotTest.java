package app.ui;

import app.ui.ThemeManager.Theme;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/** Captures de chaque écran dans les deux thèmes, pour la relecture visuelle. */
@ExtendWith(ApplicationExtension.class)
class ThemeScreenshotTest {

    private Stage stage;

    @Start
    void start(Stage stage) throws Exception {
        this.stage = stage;
        UiTestSupport.startMainWindow(stage);
    }

    @Test
    void everyScreenInBothThemes(FxRobot robot) {
        for (Theme theme : Theme.values()) {
            robot.interact(() -> {
                var scene = stage.getScene();
                scene.getStylesheets().removeAll(
                        ThemeManager.stylesheet(Theme.DARK), ThemeManager.stylesheet(Theme.LIGHT));
                scene.getStylesheets().add(ThemeManager.stylesheet(theme));
            });
            String suffix = theme.name().toLowerCase();
            robot.clickOn("#homeBtn");
            UiTestSupport.screenshot(robot, stage, "theme-home-" + suffix);
            robot.clickOn("#generateBtn");
            UiTestSupport.screenshot(robot, stage, "theme-generate-" + suffix);
            robot.clickOn("#analyzeBtn");
            UiTestSupport.screenshot(robot, stage, "theme-analyze-" + suffix);
            robot.clickOn("#securityBtn");
            UiTestSupport.screenshot(robot, stage, "theme-security-" + suffix);
        }
    }
}
