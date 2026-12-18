package app.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.testfx.util.WaitForAsyncUtils.waitFor;

import java.net.ServerSocket;
import java.util.concurrent.TimeUnit;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class ApiDownUiTest {

    private Stage stage;

    @BeforeAll
    static void pointToClosedPort() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        System.setProperty("psa.api.url", "http://127.0.0.1:" + port);
    }

    @Start
    void start(Stage stage) throws Exception {
        this.stage = stage;
        UiTestSupport.startMainWindow(stage);
    }

    @Test
    void analyzeShowsErrorWhenApiIsDown(FxRobot robot) throws Exception {
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x").clickOn("#analyzeButton");

        Label error = robot.lookup("#errorLabel").queryAs(Label.class);
        waitFor(5, TimeUnit.SECONDS, () -> error.getText().contains("Impossible de joindre l'API Flask"));
        Button analyze = robot.lookup("#analyzeButton").queryAs(Button.class);
        assertThat(analyze.isDisabled()).isFalse();
        UiTestSupport.screenshot(robot, stage, "analyze-api-down");
    }
}
