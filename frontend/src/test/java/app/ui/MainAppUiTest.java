package app.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.testfx.util.WaitForAsyncUtils.waitFor;

import java.util.concurrent.TimeUnit;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class MainAppUiTest {

    private static FakeApi api;
    private Stage stage;

    @BeforeAll
    static void startApi() throws Exception {
        api = new FakeApi();
        System.setProperty("psa.api.url", api.url());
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

    private <T extends Node> T find(FxRobot robot, String query, Class<T> type) {
        return robot.lookup(query).queryAs(type);
    }

    private void waitUntil(java.util.concurrent.Callable<Boolean> condition) throws Exception {
        waitFor(5, TimeUnit.SECONDS, condition);
    }

    @Test
    void homeScreenIsShownAtStartup(FxRobot robot, TestInfo info) {
        assertThat(robot.lookup("🔐 Unbreakable Password").tryQuery()).isPresent();
        assertThat(robot.lookup("👋 Bienvenue sur Unbreakable Password App").tryQuery()).isPresent();
        UiTestSupport.screenshot(robot, stage, "home");
    }

    @Test
    void navigationSwitchesScreens(FxRobot robot) {
        robot.clickOn("#generateBtn");
        assertThat(robot.lookup("#lengthField").tryQuery()).isPresent();
        UiTestSupport.screenshot(robot, stage, "generate-empty");

        robot.clickOn("#analyzeBtn");
        assertThat(robot.lookup("#analyzeButton").tryQuery()).isPresent();
        UiTestSupport.screenshot(robot, stage, "analyze-empty");
    }

    @Test
    void analyzeShowsLevelAndTips(FxRobot robot) throws Exception {
        api.respond("/analyze", 200, "{\"score\":95,\"level\":\"Fort\",\"feedback\":[\"Conseil A\"]}");
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x").clickOn("#analyzeButton");

        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> "Fort".equals(strength.getText()));
        Node tipsCard = find(robot, "#tipsCard", Node.class);
        waitUntil(tipsCard::isVisible);
        assertThat(robot.lookup("✔ Conseil A").tryQuery()).isPresent();
        Thread.sleep(900); // fin des animations avant la capture
        UiTestSupport.screenshot(robot, stage, "analyze-result");
    }

    @Test
    void generateShowsPasswordUnaltered(FxRobot robot) throws Exception {
        api.respond("/generate", 200, "{\"password\":\"a{b}\\\"c\\\\d\"}");
        robot.clickOn("#generateBtn").clickOn("#lengthField").write("16").clickOn("#generatebtn");

        TextField password = find(robot, "#passwordField", TextField.class);
        waitUntil(() -> "a{b}\"c\\d".equals(password.getText()));
        UiTestSupport.screenshot(robot, stage, "generate-result");
    }

    @Test
    void generateShowsApiErrorMessage(FxRobot robot) throws Exception {
        api.respond("/generate", 400, "{\"error\":\"Message API\"}");
        robot.clickOn("#generateBtn").clickOn("#lengthField").write("16").clickOn("#generatebtn");

        Label error = find(robot, "#errorlabel", Label.class);
        waitUntil(() -> error.getText().contains("Message API"));
        UiTestSupport.screenshot(robot, stage, "generate-error");
    }

    @Test
    void doubleClickSendsOneRequest(FxRobot robot) throws Exception {
        int before = api.requestCount("/analyze");
        api.respond("/analyze", 200, "{\"score\":10,\"level\":\"Faible\",\"feedback\":[]}", 500);
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x").doubleClickOn("#analyzeButton");

        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> "Faible".equals(strength.getText()));
        assertThat(api.requestCount("/analyze") - before).isEqualTo(1);
    }
}
