package app.controllers;

import app.services.ApiClient;
import app.services.dto.AnalyzeResponse;
import app.services.dto.CrackTimes;
import app.services.dto.PatternMatch;
import app.utils.MatchHighlighter;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;

/** Écran Analyser : analyse en direct pendant la saisie. */
public class AnalyzeController {

    /** Pause de saisie avant d'envoyer l'analyse. */
    static final Duration ANALYSIS_DELAY = Duration.millis(250);
    private static final String INVALID_RESPONSE = "❌ Réponse invalide de l'API.";
    private static final String API_DOWN = "❌ Impossible de joindre l'API Flask.";
    private static final String[] LEVEL_CLASSES =
            {"level-0", "level-1", "level-2", "level-3", "level-4"};

    @FXML private PasswordField passwordField;
    @FXML private TextField visiblePasswordField;
    @FXML private Button toggleVisibilityButton;
    @FXML private TextFlow highlightFlow;
    @FXML private Label errorLabel;
    @FXML private HBox strengthSegments;
    @FXML private Label strengthLabel;
    @FXML private Label guessesLabel;
    @FXML private Label onlineThrottledLabel;
    @FXML private Label onlineUnthrottledLabel;
    @FXML private Label offlineSlowLabel;
    @FXML private Label offlineFastLabel;
    @FXML private VBox tipsCard;
    @FXML private VBox matchesContainer;
    @FXML private Label warningLabel;
    @FXML private VBox tipsContainer;

    private final PauseTransition debounce = new PauseTransition(ANALYSIS_DELAY);
    private CompletableFuture<AnalyzeResponse> pending;
    private long generation;
    private AnalyzeResponse lastResult;

    @FXML
    private void initialize() {
        // Les deux champs partagent le même texte ; un seul est visible à la fois.
        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        debounce.setOnFinished(event -> analyze(passwordField.getText()));
        passwordField.textProperty().addListener((obs, old, text) -> onTextChanged(text));
    }

    @FXML
    private void toggleVisibility() {
        boolean reveal = !visiblePasswordField.isVisible();
        visiblePasswordField.setVisible(reveal);
        passwordField.setVisible(!reveal);
        toggleVisibilityButton.setText(reveal ? "Masquer" : "Afficher");
        toggleVisibilityButton.setAccessibleText(
                reveal ? "Masquer le mot de passe" : "Afficher le mot de passe");
        TextField target = reveal ? visiblePasswordField : passwordField;
        target.requestFocus();
        target.positionCaret(target.getText().length());
        updateHighlight();
    }

    private void onTextChanged(String text) {
        cancelPending();
        if (text.isEmpty()) {
            debounce.stop();
            clearResult();
            errorLabel.setText("");
            return;
        }
        debounce.playFromStart();
    }

    private void cancelPending() {
        generation++;
        if (pending != null) {
            pending.cancel(true);
            pending = null;
        }
    }

    private void analyze(String password) {
        if (password.isEmpty()) {
            return;
        }
        cancelPending();
        long current = generation;
        pending = ApiClient.getDefault().analyzeAsync(password);
        pending.whenComplete((result, error) -> Platform.runLater(() -> {
            if (current != generation) {
                return; // réponse périmée : le texte a changé depuis
            }
            pending = null;
            if (error != null) {
                Throwable cause = error instanceof CompletionException && error.getCause() != null
                        ? error.getCause() : error;
                showError(cause instanceof ApiClient.ApiException
                        ? "❌ " + cause.getMessage() : API_DOWN);
            } else if (result.score() < 0 || result.score() > 4) {
                showError(INVALID_RESPONSE);
            } else {
                showResult(password, result);
            }
        }));
    }

    private void showResult(String password, AnalyzeResponse result) {
        errorLabel.setText("");
        lastResult = result;
        lastPassword = password;
        setLevel(result.score(), result.level());
        guessesLabel.setText("Nombre d'essais estimé : 10^" + Math.round(result.guessesLog10()));

        CrackTimes times = result.crackTimes();
        onlineThrottledLabel.setText(times.onlineThrottled().display());
        onlineUnthrottledLabel.setText(times.onlineUnthrottled().display());
        offlineSlowLabel.setText(times.offlineSlow().display());
        offlineFastLabel.setText(times.offlineFast().display());

        matchesContainer.getChildren().clear();
        for (PatternMatch m : result.matches()) {
            if (!"bruteforce".equals(m.pattern())) {
                Label row = new Label("• " + m.label() + " — caractères " + (m.i() + 1)
                        + " à " + (m.j() + 1));
                row.getStyleClass().add("match-row");
                matchesContainer.getChildren().add(row);
            }
        }
        warningLabel.setText(result.feedback().warning());
        warningLabel.setVisible(!result.feedback().warning().isEmpty());
        tipsContainer.getChildren().clear();
        for (String tip : result.feedback().suggestions()) {
            Label label = new Label(tip);
            label.setWrapText(true);
            label.getStyleClass().add("tips-label");
            tipsContainer.getChildren().add(label);
        }
        showTipsCard(!matchesContainer.getChildren().isEmpty()
                || !result.feedback().warning().isEmpty()
                || !result.feedback().suggestions().isEmpty());
        updateHighlight();
    }

    private String lastPassword = "";

    private void setLevel(int score, String level) {
        List<Node> segments = strengthSegments.getChildren();
        for (int k = 0; k < segments.size(); k++) {
            Node segment = segments.get(k);
            segment.getStyleClass().removeAll("filled");
            segment.getStyleClass().removeAll(LEVEL_CLASSES);
            if (score >= 0 && k <= score) {
                segment.getStyleClass().addAll("filled", LEVEL_CLASSES[score]);
            }
        }
        strengthLabel.getStyleClass().removeAll(LEVEL_CLASSES);
        strengthLabel.setText(level);
        if (score >= 0) {
            strengthLabel.getStyleClass().add(LEVEL_CLASSES[score]);
        }
    }

    /** Surligne les motifs, seulement quand le mot de passe est affiché en clair. */
    private void updateHighlight() {
        highlightFlow.getChildren().clear();
        boolean show = visiblePasswordField.isVisible() && lastResult != null
                && lastPassword.equals(passwordField.getText());
        if (show) {
            for (MatchHighlighter.Segment s
                    : MatchHighlighter.segments(lastPassword, lastResult.matches())) {
                Text text = new Text(s.text());
                text.getStyleClass().add(s.pattern() == null ? "match-none" : "match-" + s.pattern());
                highlightFlow.getChildren().add(text);
            }
        }
        highlightFlow.setVisible(show);
        highlightFlow.setManaged(show);
    }

    private void showTipsCard(boolean show) {
        if (show && !tipsCard.isVisible()) {
            tipsCard.setOpacity(0);
            FadeTransition fade = new FadeTransition(Duration.millis(400), tipsCard);
            fade.setToValue(1);
            fade.play();
        }
        tipsCard.setVisible(show);
        tipsCard.setManaged(show);
    }

    private void showError(String message) {
        clearResult();
        errorLabel.setText(message);
    }

    private void clearResult() {
        lastResult = null;
        lastPassword = "";
        setLevel(-1, "");
        guessesLabel.setText("");
        for (Label label : List.of(onlineThrottledLabel, onlineUnthrottledLabel, offlineSlowLabel,
                offlineFastLabel)) {
            label.setText("");
        }
        matchesContainer.getChildren().clear();
        tipsContainer.getChildren().clear();
        warningLabel.setText("");
        showTipsCard(false);
        updateHighlight();
    }
}
