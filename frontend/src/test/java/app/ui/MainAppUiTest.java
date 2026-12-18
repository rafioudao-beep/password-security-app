package app.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.testfx.util.WaitForAsyncUtils.waitFor;

import java.util.concurrent.TimeUnit;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Spinner;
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
        waitFor(10, TimeUnit.SECONDS, condition); // marge pour les machines chargées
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
        assertThat(robot.lookup("#lengthSpinner").tryQuery()).isPresent();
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
        api.respond("/generate", 200, "{\"password\":\"a{b}\\\"c\\\\d\",\"entropy_bits\":104.87}");
        robot.clickOn("#generateBtn").clickOn("#generatebtn");

        TextField password = find(robot, "#passwordField", TextField.class);
        waitUntil(() -> "a{b}\"c\\d".equals(password.getText()));
        Label entropy = find(robot, "#entropyLabel", Label.class);
        waitUntil(() -> "Entropie : 104,9 bits".equals(entropy.getText()));
        UiTestSupport.screenshot(robot, stage, "generate-result");
    }

    @Test
    void generateShowsApiErrorMessage(FxRobot robot) throws Exception {
        api.respond("/generate", 400, "{\"error\":\"Message API\"}");
        robot.clickOn("#generateBtn").clickOn("#generatebtn");

        Label error = find(robot, "#errorlabel", Label.class);
        waitUntil(() -> error.getText().contains("Message API"));
        UiTestSupport.screenshot(robot, stage, "generate-error");
    }

    @Test
    void generateRequiresOneClass(FxRobot robot) throws Exception {
        int before = api.requestCount("/generate");
        robot.clickOn("#generateBtn");
        for (String box : new String[] {"#lowercaseCheck", "#uppercaseCheck", "#digitsCheck",
                "#symbolsCheck"}) {
            robot.clickOn(box);
        }
        robot.clickOn("#generatebtn");

        Label error = find(robot, "#errorlabel", Label.class);
        waitUntil(() -> error.getText().contains("Cochez au moins un type de caractères"));
        assertThat(api.requestCount("/generate")).isEqualTo(before);
        UiTestSupport.screenshot(robot, stage, "generate-no-class");
    }

    @Test
    void passphraseShownExactly(FxRobot robot) throws Exception {
        api.respond("/generate", 200,
                "{\"password\":\"Lune Verger Abri Sol9 Talus\",\"entropy_bits\":68.2}");
        robot.clickOn("#generateBtn").clickOn("Phrase de passe").clickOn("#generatebtn");

        TextField password = find(robot, "#passwordField", TextField.class);
        waitUntil(() -> "Lune Verger Abri Sol9 Talus".equals(password.getText()));
        UiTestSupport.screenshot(robot, stage, "generate-passphrase");
    }

    @Test
    void copyShowsCountdown(FxRobot robot) throws Exception {
        api.respond("/generate", 200, "{\"password\":\"abc\",\"entropy_bits\":10.0}");
        robot.clickOn("#generateBtn").clickOn("#generatebtn");
        TextField password = find(robot, "#passwordField", TextField.class);
        waitUntil(() -> "abc".equals(password.getText()));

        robot.clickOn("#copyButton");

        Label status = find(robot, "#clipboardLabel", Label.class);
        waitUntil(() -> status.getText().startsWith("Copié. Effacement du presse-papier dans 30 s"));
        UiTestSupport.screenshot(robot, stage, "generate-copied");
    }

    @Test
    void analyzeFieldIsMasked(FxRobot robot) {
        robot.clickOn("#analyzeBtn");
        Node field = robot.lookup("#passwordField").query();
        assertThat(field).isInstanceOf(PasswordField.class);
        assertThat(robot.lookup("#visiblePasswordField").query().isVisible()).isFalse();
    }

    @Test
    void toggleShowsPassword(FxRobot robot) throws Exception {
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("abc");
        Button toggle = find(robot, "#toggleVisibilityButton", Button.class);
        TextField visible = find(robot, "#visiblePasswordField", TextField.class);

        robot.clickOn(toggle);
        waitUntil(visible::isVisible);
        assertThat(visible.getText()).isEqualTo("abc");
        assertThat(toggle.getText()).isEqualTo("Masquer");
        UiTestSupport.screenshot(robot, stage, "analyze-revealed");

        robot.clickOn(toggle);
        waitUntil(() -> !visible.isVisible());
        assertThat(toggle.getText()).isEqualTo("Afficher");
        UiTestSupport.screenshot(robot, stage, "analyze-masked");
    }

    @Test
    void spinnersAreNotEditable(FxRobot robot) {
        robot.clickOn("#generateBtn");
        assertThat(find(robot, "#lengthSpinner", Spinner.class).isEditable()).isFalse();
        robot.clickOn("Phrase de passe");
        assertThat(find(robot, "#wordsSpinner", Spinner.class).isEditable()).isFalse();
        UiTestSupport.screenshot(robot, stage, "generate-passphrase-tab");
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
