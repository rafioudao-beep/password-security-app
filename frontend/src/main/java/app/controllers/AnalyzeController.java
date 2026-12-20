package app.controllers;

import app.services.ApiClient;
import app.services.dto.AnalyzeResponse;
import app.services.dto.BreachResponse;
import app.services.dto.CrackTimes;
import app.services.dto.PatternMatch;
import app.utils.MatchHighlighter;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;

/** Écran Analyser : analyse en direct pendant la saisie. */
public class AnalyzeController {

    /** Pause de saisie avant d'envoyer l'analyse. */
    static final Duration ANALYSIS_DELAY = Duration.millis(250);
    /** Pause de saisie avant la vérification des fuites (jamais à chaque frappe). */
    static final Duration BREACH_DELAY = Duration.seconds(1);
    private static final String BREACH_UNAVAILABLE =
            "Vérification des fuites indisponible : l'analyse locale reste complète.";
    private static final String[] BREACH_CLASSES =
            {"breach-found", "breach-ok", "breach-unavailable", "breach-pending"};
    private static final String INVALID_RESPONSE = "Réponse invalide de l'API.";
    private static final String API_DOWN = "Impossible de joindre l'API Flask.";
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
    @FXML private Label tipsEmptyLabel;
    @FXML private VBox matchesContainer;
    @FXML private Label warningLabel;
    @FXML private VBox tipsContainer;
    @FXML private CheckBox breachCheckBox;
    @FXML private Button breachButton;
    @FXML private Label breachLabel;

    private final PauseTransition debounce = new PauseTransition(ANALYSIS_DELAY);
    private CompletableFuture<AnalyzeResponse> pending;
    private long generation;
    private AnalyzeResponse lastResult;

    private final PauseTransition breachDebounce = new PauseTransition(BREACH_DELAY);
    private CompletableFuture<BreachResponse> breachPending;
    private long breachGeneration;
    /** Mot de passe trouvé dans une fuite : son niveau est forcé à « Très faible ». */
    private String breachFoundFor;

    @FXML
    private void initialize() {
        errorLabel.managedProperty().bind(errorLabel.textProperty().isNotEmpty());
        // Les deux champs partagent le même texte ; un seul est visible à la fois.
        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        debounce.setOnFinished(event -> analyze(passwordField.getText()));
        breachDebounce.setOnFinished(event -> checkBreach(passwordField.getText()));
        passwordField.textProperty().addListener((obs, old, text) -> onTextChanged(text));
        // Saisie faite pendant le démarrage de l'API : l'analyser dès qu'elle est prête.
        ApiClient.whenReady(() -> Platform.runLater(this::retryAfterStartup));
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
        cancelBreach();
        breachFoundFor = null;
        showBreach("", null);
        breachButton.setDisable(text.isEmpty());
        if (text.isEmpty()) {
            breachDebounce.stop();
        } else if (breachCheckBox.isSelected()) {
            breachDebounce.playFromStart();
        }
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

    @FXML
    private void onBreachOptionChanged() {
        if (breachCheckBox.isSelected()) {
            if (!passwordField.getText().isEmpty()) {
                breachDebounce.playFromStart();
            }
            return;
        }
        breachDebounce.stop();
        cancelBreach();
        breachFoundFor = null;
        showBreach("", null);
        refreshLevel();
    }

    @FXML
    private void checkBreachNow() {
        breachDebounce.stop();
        checkBreach(passwordField.getText());
    }

    private void cancelBreach() {
        breachGeneration++;
        if (breachPending != null) {
            breachPending.cancel(true);
            breachPending = null;
        }
    }

    private void checkBreach(String password) {
        if (password.isEmpty()) {
            return;
        }
        cancelBreach();
        long current = breachGeneration;
        showBreach("Vérification des fuites…", "breach-pending");
        try {
            breachPending = ApiClient.current().breachAsync(password);
        } catch (ApiClient.ApiUnavailableException e) {
            showBreach("", null); // la raison est déjà affichée sous le champ
            return;
        }
        breachPending.whenComplete((result, error) -> Platform.runLater(() -> {
            if (current != breachGeneration) {
                return; // réponse périmée : le texte ou l'option a changé depuis
            }
            breachPending = null;
            if (error != null || BreachResponse.UNAVAILABLE.equals(result.status())) {
                showBreach(BREACH_UNAVAILABLE, "breach-unavailable");
            } else if (result.found()) {
                breachFoundFor = password;
                showBreach(foundMessage(result.count()), "breach-found");
                refreshLevel();
            } else {
                showBreach("Absent des fuites connues (base Have I Been Pwned).", "breach-ok");
            }
        }));
    }

    static String foundMessage(int count) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.FRANCE);
        symbols.setGroupingSeparator('\u00a0');
        String number = new DecimalFormat("#,##0", symbols).format(count);
        // Le compte de Have I Been Pwned est un nombre d'apparitions, pas un nombre de fuites.
        return "Vu " + number + " fois dans des fuites connues : ne l'utilisez pas.";
    }

    private void showBreach(String text, String styleClass) {
        breachLabel.setText(text);
        breachLabel.getStyleClass().removeAll(BREACH_CLASSES);
        if (styleClass != null) {
            breachLabel.getStyleClass().add(styleClass);
        }
    }

    /** Niveau affiché : « Très faible » si le mot de passe saisi a été trouvé dans une fuite. */
    private void refreshLevel() {
        if (breachFoundFor != null && breachFoundFor.equals(passwordField.getText())) {
            setLevel(0, "Très faible");
        } else if (lastResult != null) {
            setLevel(lastResult.score(), lastResult.level());
        } else {
            setLevel(-1, "");
        }
    }

    private void retryAfterStartup() {
        String password = passwordField.getText();
        if (password.isEmpty()) {
            return;
        }
        analyze(password);
        if (breachCheckBox.isSelected()) {
            checkBreach(password);
        }
    }

    private void analyze(String password) {
        if (password.isEmpty()) {
            return;
        }
        cancelPending();
        long current = generation;
        try {
            pending = ApiClient.current().analyzeAsync(password);
        } catch (ApiClient.ApiUnavailableException e) {
            showError(e.getMessage());
            return;
        }
        pending.whenComplete((result, error) -> Platform.runLater(() -> {
            if (current != generation) {
                return; // réponse périmée : le texte a changé depuis
            }
            pending = null;
            if (error != null) {
                Throwable cause = error instanceof CompletionException && error.getCause() != null
                        ? error.getCause() : error;
                showError(cause instanceof ApiClient.ApiException
                        ? cause.getMessage() : API_DOWN);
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
        guessesLabel.setText("Nombre d'essais estimé : 10^" + Math.round(result.guessesLog10()));

        CrackTimes times = result.crackTimes();
        onlineThrottledLabel.setText(times.onlineThrottled().display());
        onlineUnthrottledLabel.setText(times.onlineUnthrottled().display());
        offlineSlowLabel.setText(times.offlineSlow().display());
        offlineFastLabel.setText(times.offlineFast().display());

        matchesContainer.getChildren().clear();
        for (PatternMatch m : result.matches()) {
            if (!"bruteforce".equals(m.pattern())) {
                Label row = new Label(m.label() + ", caractères " + (m.i() + 1)
                        + " à " + (m.j() + 1));
                row.setWrapText(true);
                row.setMinHeight(Region.USE_PREF_SIZE);
                row.getStyleClass().addAll("match-row", "match-" + m.pattern());
                matchesContainer.getChildren().add(row);
            }
        }
        warningLabel.setText(result.feedback().warning());
        warningLabel.setVisible(!result.feedback().warning().isEmpty());
        warningLabel.setManaged(warningLabel.isVisible());
        tipsContainer.getChildren().clear();
        for (String tip : result.feedback().suggestions()) {
            Label label = new Label(tip);
            label.setWrapText(true);
            label.setMinHeight(Region.USE_PREF_SIZE);
            label.getStyleClass().add("tips-label");
            tipsContainer.getChildren().add(label);
        }
        boolean found = !matchesContainer.getChildren().isEmpty()
                || !result.feedback().warning().isEmpty()
                || !result.feedback().suggestions().isEmpty();
        showFindingsPlaceholder(found ? null : "Aucun motif courant trouvé.");
        updateHighlight();
        // Le niveau en dernier : quand il s'affiche, le reste du résultat est déjà en place.
        refreshLevel();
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

    /** La carte des motifs reste en place ; sans résultat, une phrase dit ce qu'elle contiendra. */
    private void showFindingsPlaceholder(String text) {
        tipsEmptyLabel.setText(text == null ? "" : text);
        tipsEmptyLabel.setVisible(text != null);
        tipsEmptyLabel.setManaged(text != null);
    }

    private void showError(String message) {
        clearResult();
        errorLabel.setText(message);
    }

    private void clearResult() {
        lastResult = null;
        lastPassword = "";
        refreshLevel();
        guessesLabel.setText("");
        for (Label label : List.of(onlineThrottledLabel, onlineUnthrottledLabel, offlineSlowLabel,
                offlineFastLabel)) {
            label.setText("");
        }
        matchesContainer.getChildren().clear();
        tipsContainer.getChildren().clear();
        warningLabel.setText("");
        warningLabel.setManaged(false);
        showFindingsPlaceholder("Les motifs trouvés s'afficheront ici.");
        updateHighlight();
    }
}
