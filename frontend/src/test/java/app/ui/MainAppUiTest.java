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
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import java.util.prefs.Preferences;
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
        Preferences.userRoot().node(System.getProperty("psa.prefs.node")).clear();
        api = new FakeApi();
        System.setProperty("psa.api.url", api.url());
        System.setProperty("psa.api.token", FakeApi.TOKEN);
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
        assertThat(robot.lookup("Unbreakable Password").tryQuery()).isPresent();
        assertThat(robot.lookup("Générez des mots de passe solides et vérifiez ceux que vous utilisez déjà, "
                + "sans qu'ils quittent votre ordinateur.").tryQuery()).isPresent();
        Label habits = robot.lookup("Trois habitudes").queryAs(Label.class);
        var bounds = habits.localToScene(habits.getBoundsInLocal());
        assertThat(bounds.getMaxY()).as("habitudes visibles sans défiler").isLessThan(600);
        for (String tileText : new String[] {"Un mot de passe ou une phrase de passe, tiré au hasard.",
                "Le temps qu'il faudrait pour le deviner, et s'il a déjà fuité."}) {
            Text shown = (Text) robot.lookup(tileText).queryAs(Label.class).lookup(".text");
            assertThat(shown.getText()).as("texte de tuile non coupé").isEqualTo(tileText);
        }
        assertThat(robot.lookup("Utilisez un mot de passe différent pour chaque compte.").tryQuery()).isPresent();
        UiTestSupport.screenshot(robot, stage, "home");
    }

    @Test
    void navigationItemsHaveIcons(FxRobot robot) {
        for (String id : new String[] {"#homeBtn", "#generateBtn", "#analyzeBtn", "#securityBtn", "#themeToggle"}) {
            assertThat(find(robot, id, Button.class).getGraphic()).as(id).isInstanceOf(SVGPath.class);
        }
    }

    @Test
    void brandIsNotTruncated(FxRobot robot) {
        Label brand = find(robot, "#brandLabel", Label.class);
        Text shown = (Text) brand.lookup(".text");
        assertThat(shown.getText()).isEqualTo("Unbreakable Password");
    }

    @Test
    void themeToggleSwitchesAndPersists(FxRobot robot) {
        Button toggle = find(robot, "#themeToggle", Button.class);
        assertThat(toggle.getText()).isEqualTo("Thème clair");
        assertThat(toggle.getAccessibleText()).isNotBlank();

        robot.clickOn(toggle);
        assertThat(stage.getScene().getStylesheets()).anyMatch(s -> s.endsWith("theme-light.css"))
                .noneMatch(s -> s.endsWith("theme-dark.css"));
        assertThat(toggle.getText()).isEqualTo("Thème sombre");
        assertThat(ThemeManager.shared().current()).isEqualTo(ThemeManager.Theme.LIGHT);
        UiTestSupport.screenshot(robot, stage, "shell-light");

        robot.clickOn(toggle);
        assertThat(stage.getScene().getStylesheets()).anyMatch(s -> s.endsWith("theme-dark.css"));
        assertThat(toggle.getText()).isEqualTo("Thème clair");
        assertThat(ThemeManager.shared().current()).isEqualTo(ThemeManager.Theme.DARK);
        UiTestSupport.screenshot(robot, stage, "shell-dark");
    }

    private static boolean isEmoji(int cp) {
        return (cp >= 0x1F000 && cp <= 0x1FAFF) || (cp >= 0x2600 && cp <= 0x27BF)
                || (cp >= 0x2300 && cp <= 0x23FF) || (cp >= 0x2B00 && cp <= 0x2BFF) || cp == 0xFE0F;
    }

    private void assertNoEmojiOnScreen(FxRobot robot, String screen) {
        robot.lookup(n -> n instanceof javafx.scene.control.Labeled || n instanceof Text).queryAll().forEach(n -> {
            String text = n instanceof Text t ? t.getText() : ((javafx.scene.control.Labeled) n).getText();
            if (text != null) {
                assertThat(text.codePoints().filter(MainAppUiTest::isEmoji).count())
                        .as(screen + " : " + text).isZero();
            }
        });
    }

    @Test
    void noEmojiInScreens(FxRobot robot) {
        assertNoEmojiOnScreen(robot, "Accueil");
        robot.clickOn("#generateBtn");
        for (String id : new String[] {"#lowercaseCheck", "#uppercaseCheck", "#digitsCheck", "#symbolsCheck"}) {
            robot.clickOn(id);
        }
        robot.clickOn("#generatebtn");
        assertThat(find(robot, "#errorlabel", Label.class).getText()).isNotBlank();
        assertNoEmojiOnScreen(robot, "Générer");
        robot.clickOn("#analyzeBtn");
        assertNoEmojiOnScreen(robot, "Analyser");
        robot.clickOn("#securityBtn");
        assertNoEmojiOnScreen(robot, "Sécurité");
    }

    @Test
    void noEmojiInSources() throws Exception {
        try (var files = java.nio.file.Files.walk(java.nio.file.Path.of("src", "main"))) {
            for (var file : files.filter(f -> f.toString().matches(".*\\.(java|fxml|css)$")).toList()) {
                String text = java.nio.file.Files.readString(file);
                assertThat(text.codePoints().filter(MainAppUiTest::isEmoji).count()).as(file.toString()).isZero();
            }
        }
    }

    @Test
    void copyButtonHasAccessibleText(FxRobot robot) {
        robot.clickOn("#generateBtn");
        Button copy = find(robot, "#copyButton", Button.class);
        assertThat(copy.getGraphic()).isInstanceOf(SVGPath.class);
        assertThat(copy.getAccessibleText()).isEqualTo("Copier le mot de passe");
    }

    private static String token(ThemeManager.Theme theme, String name) throws Exception {
        String file = theme == ThemeManager.Theme.LIGHT ? "theme-light.css" : "theme-dark.css";
        return ThemeContrastTest.tokens(file).get("-psa-" + name);
    }

    @Test
    void tabReachesEveryControlOnAnalyze(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(1, "Faible"));
        api.respond(FakeApi.BREACH, 200, breach("not_found", 0));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");
        Button breachButton = find(robot, "#breachButton", Button.class);
        waitUntil(() -> !breachButton.isDisabled());

        java.util.List<String> visited = new java.util.ArrayList<>();
        for (int k = 0; k < 12; k++) {
            robot.type(javafx.scene.input.KeyCode.TAB);
            Node focused = stage.getScene().getFocusOwner();
            visited.add(focused == null ? "null" : String.valueOf(focused.getId()));
        }
        assertThat(visited).contains("toggleVisibilityButton", "breachCheckBox", "breachButton",
                "homeBtn", "themeToggle");
    }

    @Test
    void focusRingUsesAccent(FxRobot robot) throws Exception {
        robot.clickOn("#analyzeBtn");
        Button toggle = find(robot, "#toggleVisibilityButton", Button.class);
        robot.interact(toggle::requestFocus);
        org.testfx.util.WaitForAsyncUtils.waitForFxEvents();
        assertThat(toggle.getBackground().getFills().get(0).getFill())
                .isEqualTo(javafx.scene.paint.Color.web(token(ThemeManager.Theme.DARK, "accent")));
    }

    @Test
    void focusedTabPaneShowsRing(FxRobot robot) throws Exception {
        robot.clickOn("#generateBtn");
        javafx.scene.control.TabPane tabs = find(robot, "#modeTabs", javafx.scene.control.TabPane.class);
        robot.interact(tabs::requestFocus);
        org.testfx.util.WaitForAsyncUtils.waitForFxEvents();
        javafx.scene.layout.Region selected = (javafx.scene.layout.Region) tabs.lookup(".tab:selected");
        assertThat(selected.getBackground().getFills().get(0).getFill())
                .isEqualTo(javafx.scene.paint.Color.web(token(ThemeManager.Theme.DARK, "text")));
    }

    @Test
    void focusedChoiceItemIsReadable(FxRobot robot) throws Exception {
        robot.clickOn("#generateBtn").clickOn("Phrase de passe");
        javafx.scene.control.ChoiceBox<?> choice = find(robot, "#separatorChoice",
                javafx.scene.control.ChoiceBox.class);
        robot.interact(choice::show);
        robot.type(javafx.scene.input.KeyCode.DOWN);
        org.testfx.util.WaitForAsyncUtils.waitForFxEvents();
        try {
            Node item = robot.lookup(n -> n.getStyleClass().contains("menu-item") && n.isFocused())
                    .query();
            Label label = (Label) item.lookup(".label");
            var bg = (javafx.scene.paint.Color) ((javafx.scene.layout.Region) item)
                    .getBackground().getFills().get(0).getFill();
            var fg = (javafx.scene.paint.Color) label.getTextFill();
            assertThat(ThemeContrastTest.ratio(hex(fg), hex(bg))).as(label.getText())
                    .isGreaterThanOrEqualTo(4.5);
        } finally {
            robot.interact(choice::hide);
        }
    }

    private static String hex(javafx.scene.paint.Color c) {
        return String.format("#%02X%02X%02X", Math.round(c.getRed() * 255),
                Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
    }

    @Test
    void emptySegmentsUseVisibleColour(FxRobot robot) throws Exception {
        robot.clickOn("#analyzeBtn");
        javafx.scene.layout.Region segment = robot.lookup(".strength-segment").queryAs(
                javafx.scene.layout.Region.class);
        assertThat(segment.getBackground().getFills().get(0).getFill())
                .isEqualTo(javafx.scene.paint.Color.web(token(ThemeManager.Theme.DARK, "border-strong")));
    }

    @Test
    void toggleThemeWhileResultShown(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(1, "Faible"));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("xyz");
        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> "Faible".equals(strength.getText()));
        robot.clickOn("#toggleVisibilityButton");
        TextFlow flow = find(robot, "#highlightFlow", TextFlow.class);
        waitUntil(flow::isVisible);

        try {
            robot.clickOn("#themeToggle");
            org.testfx.util.WaitForAsyncUtils.waitForFxEvents();
            assertThat(flow.isVisible()).isTrue();
            Text first = (Text) flow.getChildren().get(0);
            assertThat(first.getFill()).isEqualTo(
                    javafx.scene.paint.Color.web(token(ThemeManager.Theme.LIGHT, "level-0")));
            assertThat(strength.getBackground().getFills().get(0).getFill()).isEqualTo(
                    javafx.scene.paint.Color.web(token(ThemeManager.Theme.LIGHT, "level-1")));
            UiTestSupport.screenshot(robot, stage, "analyze-highlight-light");
        } finally {
            robot.clickOn("#themeToggle");
        }
    }

    @Test
    void securityShowsHashWithPrefixMarked(FxRobot robot) {
        robot.clickOn("#securityBtn");
        Text prefix = robot.lookup(".hash-prefix").queryAs(Text.class);
        Text rest = robot.lookup(".hash-rest").queryAs(Text.class);
        assertThat(prefix.getText() + rest.getText()).isEqualTo("5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8");
        assertThat(prefix.getText()).isEqualTo("5BAA6");
        assertThat(prefix.getFont().getFamily()).isEqualTo("IBM Plex Mono");
    }

    @Test
    void navigationSwitchesScreens(FxRobot robot) {
        robot.clickOn("#generateBtn");
        assertThat(robot.lookup("#lengthSpinner").tryQuery()).isPresent();
        UiTestSupport.screenshot(robot, stage, "generate-empty");

        robot.clickOn("#analyzeBtn");
        assertThat(robot.lookup("#strengthSegments").tryQuery()).isPresent();
        UiTestSupport.screenshot(robot, stage, "analyze-empty");
    }

    @Test
    void generateShowsPasswordUnaltered(FxRobot robot) throws Exception {
        api.respond(FakeApi.GENERATE, 200, "{\"password\":\"a{b}\\\"c\\\\d\",\"entropy_bits\":104.87}");
        robot.clickOn("#generateBtn").clickOn("#generatebtn");

        TextField password = find(robot, "#passwordField", TextField.class);
        waitUntil(() -> "a{b}\"c\\d".equals(password.getText()));
        UiTestSupport.screenshot(robot, stage, "generate-result");
    }

    @Test
    void generateShowsApiErrorMessage(FxRobot robot) throws Exception {
        api.respond(FakeApi.GENERATE, 400, "{\"error\":\"Message API\"}");
        robot.clickOn("#generateBtn").clickOn("#generatebtn");

        Label error = find(robot, "#errorlabel", Label.class);
        waitUntil(() -> error.getText().contains("Message API"));
        UiTestSupport.screenshot(robot, stage, "generate-error");
    }

    @Test
    void generateRequiresOneClass(FxRobot robot) throws Exception {
        int before = api.requestCount(FakeApi.GENERATE);
        robot.clickOn("#generateBtn");
        for (String box : new String[] {"#lowercaseCheck", "#uppercaseCheck", "#digitsCheck",
                "#symbolsCheck"}) {
            robot.clickOn(box);
        }
        robot.clickOn("#generatebtn");

        Label error = find(robot, "#errorlabel", Label.class);
        waitUntil(() -> error.getText().contains("Cochez au moins un type de caractères"));
        assertThat(api.requestCount(FakeApi.GENERATE)).isEqualTo(before);
        UiTestSupport.screenshot(robot, stage, "generate-no-class");
    }

    @Test
    void passphraseShownExactly(FxRobot robot) throws Exception {
        api.respond(FakeApi.GENERATE, 200,
                "{\"password\":\"Lune Verger Abri Sol9 Talus\",\"entropy_bits\":68.2}");
        robot.clickOn("#generateBtn").clickOn("Phrase de passe").clickOn("#generatebtn");

        TextField password = find(robot, "#passwordField", TextField.class);
        waitUntil(() -> "Lune Verger Abri Sol9 Talus".equals(password.getText()));
        UiTestSupport.screenshot(robot, stage, "generate-passphrase");
    }

    @Test
    void copyShowsCountdown(FxRobot robot) throws Exception {
        api.respond(FakeApi.GENERATE, 200, "{\"password\":\"abc\",\"entropy_bits\":10.0}");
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

    /** Réponse d'analyse minimale avec un motif "dictionary" sur le premier caractère. */
    static String analysis(int score, String level) {
        return "{\"score\":" + score + ",\"level\":\"" + level + "\",\"guesses_log10\":2.3,"
                + "\"crack_times\":{\"online_throttled\":{\"seconds\":7200,\"display\":\"2 heures\"},"
                + "\"online_unthrottled\":{\"seconds\":20,\"display\":\"20 secondes\"},"
                + "\"offline_slow\":{\"seconds\":0.02,\"display\":\"instantané\"},"
                + "\"offline_fast\":{\"seconds\":2e-8,\"display\":\"instantané\"}},"
                + "\"matches\":[{\"pattern\":\"dictionary\",\"i\":0,\"j\":0,\"token\":\"x\","
                + "\"label\":\"Mot de passe courant\",\"guesses_log10\":2.3}],"
                + "\"feedback\":{\"warning\":\"Avertissement\",\"suggestions\":[\"Conseil A\"]}}";
    }

    /** Comme {@link #analysis}, avec un avertissement et des conseils choisis. */
    static String analysisWithFeedback(String warning, String... suggestions) {
        StringBuilder tips = new StringBuilder();
        for (String tip : suggestions) {
            tips.append(tips.length() == 0 ? "" : ",").append('"').append(tip).append('"');
        }
        return analysis(1, "Faible").replace(
                "\"feedback\":{\"warning\":\"Avertissement\",\"suggestions\":[\"Conseil A\"]}",
                "\"feedback\":{\"warning\":\"" + warning + "\",\"suggestions\":[" + tips + "]}");
    }

    private static void assertInsideWindow(Node node, String what) {
        var b = node.localToScene(node.getBoundsInLocal());
        assertThat(b.getMinY()).as(what + " (haut)").isGreaterThanOrEqualTo(0);
        assertThat(b.getMaxY()).as(what + " (bas)").isLessThanOrEqualTo(600);
        assertThat(b.getMaxX()).as(what + " (droite)").isLessThanOrEqualTo(1000);
    }

    @Test
    void findingsCardShowsEmptyStateBeforeAnyResult(FxRobot robot) {
        robot.clickOn("#analyzeBtn");
        assertThat(find(robot, "#tipsCard", Node.class).isVisible()).isTrue();
        assertThat(robot.lookup("Les points faibles trouvés s'afficheront ici.").tryQuery()).isPresent();
    }

    @Test
    void findingsVisibleWithoutScrolling(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(1, "Faible"));
        api.respond(FakeApi.BREACH, 200, breach("not_found", 0));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");
        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> "Faible".equals(strength.getText()));
        assertInsideWindow(find(robot, "#tipsCard", Node.class), "carte des motifs");
        assertInsideWindow(robot.lookup("Conseil A").query(), "premier conseil");
        assertInsideWindow(find(robot, "#offlineFastLabel", Node.class), "temps hors ligne rapide");
    }

    @Test
    void longestCrackTimesAreNeverCut(FxRobot robot) throws Exception {
        String longest = "plus de 100 siècles";
        api.respond(FakeApi.ANALYZE, 200, analysis(4, "Très fort")
                .replace("2 heures", longest).replace("20 secondes", longest).replace("instantané", longest));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");
        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> "Très fort".equals(strength.getText()));
        org.testfx.util.WaitForAsyncUtils.waitForFxEvents();
        for (String id : new String[] {"#onlineThrottledLabel", "#onlineUnthrottledLabel",
                "#offlineSlowLabel", "#offlineFastLabel"}) {
            Text shown = (Text) find(robot, id, Label.class).lookup(".text");
            assertThat(shown.getText()).as(id).isEqualTo(longest);
        }
    }

    @Test
    void emptyErrorTakesNoSpace(FxRobot robot) {
        robot.clickOn("#analyzeBtn");
        assertThat(find(robot, "#errorLabel", Label.class).isManaged()).isFalse();
    }

    @Test
    void longFeedbackStaysReadable(FxRobot robot) throws Exception {
        String warning = "Ce mot de passe ressemble beaucoup à ceux que les attaquants essaient en premier, "
                + "parce qu'il suit un modèle courant : un mot du dictionnaire suivi d'une année récente.";
        api.respond(FakeApi.ANALYZE, 200, analysisWithFeedback(warning,
                "Conseil un", "Conseil deux", "Conseil trois", "Conseil quatre", "Dernier conseil"));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");
        waitUntil(() -> robot.lookup("Dernier conseil").tryQuery().isPresent());
        org.testfx.util.WaitForAsyncUtils.waitForFxEvents();

        Label warningLabel = find(robot, "#warningLabel", Label.class);
        Text shown = (Text) warningLabel.lookup(".text");
        assertThat(shown.getText()).as("avertissement entier").isEqualTo(warning);

        javafx.scene.control.ScrollPane scroll = robot.lookup(".analyze-scroll")
                .queryAs(javafx.scene.control.ScrollPane.class);
        robot.interact(() -> scroll.setVvalue(scroll.getVmax()));
        robot.interact(() -> { });
        assertInsideWindow(robot.lookup("Dernier conseil").query(), "dernier conseil après défilement");
        UiTestSupport.screenshot(robot, stage, "analyze-long-feedback");
    }

    @Test
    void analyzeShowsLiveResult(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(1, "Faible"));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");

        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> "Faible".equals(strength.getText()));
        long filled = robot.lookup(".strength-segment").queryAll().stream()
                .filter(n -> n.getStyleClass().contains("filled")).count();
        assertThat(filled).isEqualTo(2);
        assertThat(find(robot, "#offlineFastLabel", Label.class).getText()).isEqualTo("instantané");
        assertThat(find(robot, "#onlineThrottledLabel", Label.class).getText()).isEqualTo("2 heures");
        assertThat(find(robot, "#warningLabel", Label.class).getText()).isEqualTo("Avertissement");
        Node tipsCard = find(robot, "#tipsCard", Node.class);
        waitUntil(tipsCard::isVisible);
        assertThat(robot.lookup("Conseil A").tryQuery()).isPresent();
        assertThat(find(robot, "#matchesContainer", VBox.class).getChildren()).hasSize(1);
        Thread.sleep(900); // fin des animations avant la capture
        UiTestSupport.screenshot(robot, stage, "analyze-result");
    }

    @Test
    void typingIsDebounced(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(1, "Faible"));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField");
        int before = api.requestCount(FakeApi.ANALYZE);
        robot.write("abcd");
        Thread.sleep(800);
        assertThat(api.requestCount(FakeApi.ANALYZE) - before).isEqualTo(1);
    }

    @Test
    void staleAnalysisIsIgnored(FxRobot robot) throws Exception {
        api.respondWith(FakeApi.ANALYZE, body -> body.contains("\"a\"")
                ? new FakeApi.Reply(200, analysis(0, "Très faible"), 1500)
                : new FakeApi.Reply(200, analysis(4, "Très fort"), 0));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("a");
        Thread.sleep(400);
        robot.write("b");

        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> "Très fort".equals(strength.getText()));
        Thread.sleep(1600);
        assertThat(strength.getText()).isEqualTo("Très fort");
    }

    @Test
    void clearingFieldResetsResult(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(1, "Faible"));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");
        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> "Faible".equals(strength.getText()));

        int before = api.requestCount(FakeApi.ANALYZE);
        robot.interact(() -> find(robot, "#passwordField", PasswordField.class).clear());
        waitUntil(() -> strength.getText().isEmpty());
        Thread.sleep(600);
        assertThat(api.requestCount(FakeApi.ANALYZE)).isEqualTo(before);
    }

    @Test
    void highlightOnlyWhenRevealed(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(1, "Faible"));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("xyz");
        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> "Faible".equals(strength.getText()));
        TextFlow flow = find(robot, "#highlightFlow", TextFlow.class);
        assertThat(flow.isVisible()).isFalse();

        robot.clickOn("#toggleVisibilityButton");
        waitUntil(flow::isVisible);
        assertThat(flow.getChildren()).anySatisfy(
                n -> assertThat(n.getStyleClass()).contains("match-dictionary"));
        UiTestSupport.screenshot(robot, stage, "analyze-highlight");
    }

    @Test
    void screensAvoidJargon(FxRobot robot) {
        for (String screen : new String[] {"#homeBtn", "#generateBtn", "#analyzeBtn", "#securityBtn"}) {
            robot.clickOn(screen);
            assertThat(robot.lookup(".label").queryAllAs(Label.class)).as(screen).isNotEmpty()
                    .allSatisfy(l -> assertThat(l.getText()).doesNotContainIgnoringCase("entropie",
                            "SHA-1", "k-anonymity", "bcrypt", "MD5", "hachage", "GPU", "127.0.0.1", "Flask", ".md"));
        }
    }

    static String breach(String status, int count) {
        return "{\"status\":\"" + status + "\",\"count\":" + count + "}";
    }

    @Test
    void foundPasswordForcesVeryWeak(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(4, "Très fort"));
        api.respond(FakeApi.BREACH, 200, breach("found", 3));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");

        Label breachLabel = find(robot, "#breachLabel", Label.class);
        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> breachLabel.getText().contains("Vu 3 fois dans des fuites connues"));
        waitUntil(() -> "Très faible".equals(strength.getText()));
        assertThat(breachLabel.getStyleClass()).contains("breach-found");
        Thread.sleep(900);
        UiTestSupport.screenshot(robot, stage, "analyze-breach-found");
    }

    @Test
    void breachAnswerBeforeAnalysisStillForcesVeryWeak(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(4, "Très fort"), 2000);
        api.respond(FakeApi.BREACH, 200, breach("found", 1));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");

        Label breachLabel = find(robot, "#breachLabel", Label.class);
        waitUntil(() -> breachLabel.getText().contains("Vu 1 fois dans des fuites connues"));
        Label time = find(robot, "#offlineFastLabel", Label.class);
        waitUntil(() -> !time.getText().isEmpty()); // l'analyse est arrivée après
        assertThat(find(robot, "#strengthLabel", Label.class).getText()).isEqualTo("Très faible");
    }

    @Test
    void uncheckedOptionSendsNoBreachRequest(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(2, "Moyen"));
        api.respond(FakeApi.BREACH, 200, breach("not_found", 0));
        robot.clickOn("#analyzeBtn").clickOn("#breachCheckBox");
        int before = api.requestCount(FakeApi.BREACH);
        robot.clickOn("#passwordField").write("x");
        Thread.sleep(1600);
        assertThat(api.requestCount(FakeApi.BREACH)).isEqualTo(before);

        robot.clickOn("#breachButton");
        Label breachLabel = find(robot, "#breachLabel", Label.class);
        waitUntil(() -> breachLabel.getText().startsWith("Absent des fuites connues"));
        assertThat(api.requestCount(FakeApi.BREACH)).isEqualTo(before + 1);
    }

    @Test
    void staleBreachAnswerIsIgnored(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(3, "Fort"));
        api.respondWith(FakeApi.BREACH, body -> body.contains("\"abc\"")
                ? new FakeApi.Reply(200, breach("found", 7), 1500)
                : new FakeApi.Reply(200, breach("not_found", 0), 0));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("abc");
        int before = api.requestCount(FakeApi.BREACH);
        waitUntil(() -> api.requestCount(FakeApi.BREACH) > before);
        robot.write("d");

        Label breachLabel = find(robot, "#breachLabel", Label.class);
        Label strength = find(robot, "#strengthLabel", Label.class);
        waitUntil(() -> breachLabel.getText().startsWith("Absent des fuites connues"));
        Thread.sleep(1600);
        assertThat(breachLabel.getText()).startsWith("Absent des fuites connues");
        assertThat(strength.getText()).isEqualTo("Fort");
    }

    @Test
    void unavailableBreachCheckShowsMessage(FxRobot robot) throws Exception {
        api.respond(FakeApi.ANALYZE, 200, analysis(2, "Moyen"));
        api.respond(FakeApi.BREACH, 200, breach("unavailable", 0));
        robot.clickOn("#analyzeBtn").clickOn("#passwordField").write("x");

        Label breachLabel = find(robot, "#breachLabel", Label.class);
        waitUntil(() -> breachLabel.getText().contains("indisponible"));
        assertThat(find(robot, "#strengthLabel", Label.class).getText()).isEqualTo("Moyen");
    }

    @Test
    void securityScreenExplainsKAnonymity(FxRobot robot) throws Exception {
        robot.clickOn("#securityBtn");

        assertThat(robot.lookup(".label").queryAllAs(Label.class).stream()
                .anyMatch(l -> l.isVisible() && l.getText().contains("5BAA6"))).isTrue();
        assertThat(find(robot, "#securityBtn", Node.class).getStyleClass()).contains("active");
        assertThat(find(robot, "#analyzeBtn", Node.class).getStyleClass()).doesNotContain("active");
        UiTestSupport.screenshot(robot, stage, "security");
    }
}
