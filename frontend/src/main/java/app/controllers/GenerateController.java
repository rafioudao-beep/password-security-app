package app.controllers;

import static app.utils.StyleSetter.setErrorStyle;
import static app.utils.StyleSetter.setLoadingStyle;


import app.services.ApiClient;
import app.services.dto.GenerateResponse;
import app.services.dto.PassphraseOptions;
import app.services.dto.PasswordOptions;
import app.ui.Icons;
import app.utils.EntropyFormat;
import app.utils.SecureClipboard;
import app.utils.StyleSetter;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory.IntegerSpinnerValueFactory;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.util.Duration;

public class GenerateController {

    /** Libellés affichés → séparateurs envoyés à l'API. */
    private static final Map<String, String> SEPARATORS = new LinkedHashMap<>();

    static {
        SEPARATORS.put("Tiret (-)", "-");
        SEPARATORS.put("Point (.)", ".");
        SEPARATORS.put("Espace", " ");
        SEPARATORS.put("Tiret bas (_)", "_");
    }

    @FXML private TabPane modeTabs;
    @FXML private Spinner<Integer> lengthSpinner;
    @FXML private CheckBox lowercaseCheck;
    @FXML private CheckBox uppercaseCheck;
    @FXML private CheckBox digitsCheck;
    @FXML private CheckBox symbolsCheck;
    @FXML private CheckBox ambiguousCheck;
    @FXML private Spinner<Integer> wordsSpinner;
    @FXML private ChoiceBox<String> separatorChoice;
    @FXML private CheckBox capitalizeCheck;
    @FXML private CheckBox addDigitCheck;
    @FXML private Button generatebtn;
    @FXML private TextField passwordField;
    @FXML private Label entropyLabel;
    @FXML private Label errorlabel;
    @FXML private Label clipboardLabel;
    @FXML private Button copyButton;

    private Timeline countdown;
    private int secondsLeft;
    private long copyId;

    @FXML
    private void initialize() {
        copyButton.setGraphic(Icons.copy());
        lengthSpinner.setValueFactory(new IntegerSpinnerValueFactory(8, 64, 16));
        wordsSpinner.setValueFactory(new IntegerSpinnerValueFactory(4, 10, 6));
        separatorChoice.getItems().setAll(SEPARATORS.keySet());
        separatorChoice.getSelectionModel().selectFirst();
    }

    private boolean passphraseMode() {
        return modeTabs.getSelectionModel().getSelectedIndex() == 1;
    }

    @FXML
    private void generate() {
        if (!passphraseMode() && !(lowercaseCheck.isSelected() || uppercaseCheck.isSelected()
                || digitsCheck.isSelected() || symbolsCheck.isSelected())) {
            setErrorStyle(errorlabel, "Cochez au moins un type de caractères.");
            return;
        }

        PasswordOptions passwordOptions = new PasswordOptions(lengthSpinner.getValue(),
                lowercaseCheck.isSelected(), uppercaseCheck.isSelected(),
                digitsCheck.isSelected(), symbolsCheck.isSelected(),
                ambiguousCheck.isSelected());
        PassphraseOptions passphraseOptions = new PassphraseOptions(wordsSpinner.getValue(),
                SEPARATORS.get(separatorChoice.getValue()), capitalizeCheck.isSelected(),
                addDigitCheck.isSelected());
        boolean passphrase = passphraseMode();

        setLoadingStyle(errorlabel, "Génération en cours…");
        passwordField.clear();
        entropyLabel.setText("");
        generatebtn.setDisable(true);

        Thread worker = new Thread(() -> {
            try {
                ApiClient api = ApiClient.current();
                GenerateResponse response = passphrase
                        ? api.generatePassphrase(passphraseOptions)
                        : api.generatePassword(passwordOptions);
                Platform.runLater(() -> {
                    passwordField.setText(response.password());
                    entropyLabel.setText(EntropyFormat.format(response.entropyBits()));
                    StyleSetter.clear(errorlabel);
                });
            } catch (ApiClient.ApiException | ApiClient.ApiUnavailableException e) {
                Platform.runLater(() -> setErrorStyle(errorlabel, e.getMessage()));
            } catch (Exception e) {
                Platform.runLater(() ->
                        setErrorStyle(errorlabel, "Impossible de joindre l'API Flask."));
                e.printStackTrace();
            } finally {
                Platform.runLater(() -> generatebtn.setDisable(false));
            }
        });
        worker.setDaemon(true); // ne bloque pas la fermeture de l'application
        worker.start();
    }

    @FXML
    private void copyPassword() {
        String value = passwordField.getText();
        if (value == null || value.isEmpty()) {
            return;
        }
        copyId = SecureClipboard.shared().copy(value);

        if (countdown != null) {
            countdown.stop();
        }
        secondsLeft = (int) SecureClipboard.CLEAR_AFTER.toSeconds();
        showCountdown();
        countdown = new Timeline(new KeyFrame(Duration.seconds(1), e -> tick()));
        countdown.setCycleCount(secondsLeft);
        countdown.play();
    }

    private void tick() {
        secondsLeft--;
        if (secondsLeft > 0) {
            showCountdown();
            return;
        }
        boolean cleared = SecureClipboard.shared().clearIfCurrent(copyId);
        clipboardLabel.setText(cleared ? "Presse-papier effacé." : "");
    }

    private void showCountdown() {
        clipboardLabel.setText(
                "Copié. Effacement du presse-papier dans " + secondsLeft + " s.");
    }
}
