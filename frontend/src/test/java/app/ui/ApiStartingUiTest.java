package app.ui;

import static org.testfx.util.WaitForAsyncUtils.waitFor;

import app.services.ApiClient;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/** L'interface reste utilisable pendant que l'API démarre. */
@ExtendWith(ApplicationExtension.class)
class ApiStartingUiTest {

    private static final String STARTING = "Démarrage de l'API…";

    private static FakeApi api;
    private static CompletableFuture<ApiClient> starting;
    private Stage stage;

    @BeforeAll
    static void pendingApi() throws Exception {
        api = new FakeApi();
        starting = new CompletableFuture<>();
        ApiClient.setDefault(starting);
    }

    @AfterAll
    static void stopApi() {
        api.stop();
    }

    @Start
    void start(Stage stage) throws Exception {
        this.stage = stage;
        UiTestSupport.startMainWindow(stage);
    }

    @Test
    void actionsWaitForStartingApi(FxRobot robot) throws Exception {
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");
        Label analyzeError = robot.lookup("#errorLabel").queryAs(Label.class);
        waitFor(5, TimeUnit.SECONDS, () -> analyzeError.getText().equals(STARTING));
        Label breach = robot.lookup("#breachLabel").queryAs(Label.class);
        waitFor(5, TimeUnit.SECONDS, () -> breach.getText().contains("indisponible"));
        UiTestSupport.screenshot(robot, stage, "analyze-api-starting");

        robot.clickOn("#generateBtn").clickOn("#generatebtn");
        Label generateError = robot.lookup("#errorlabel").queryAs(Label.class);
        waitFor(5, TimeUnit.SECONDS, () -> generateError.getText().equals(STARTING));

        api.respond(FakeApi.ANALYZE, 200, MainAppUiTest.analysis(1, "Faible"));
        starting.complete(new ApiClient(URI.create(api.url()), FakeApi.TOKEN, Duration.ofSeconds(5)));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("y");
        Label strength = robot.lookup("#strengthLabel").queryAs(Label.class);
        waitFor(10, TimeUnit.SECONDS, () -> "Faible".equals(strength.getText()));
        Label freshError = robot.lookup("#errorLabel").queryAs(Label.class); // vue rechargée
        waitFor(5, TimeUnit.SECONDS, () -> freshError.getText().isEmpty());
    }
}
