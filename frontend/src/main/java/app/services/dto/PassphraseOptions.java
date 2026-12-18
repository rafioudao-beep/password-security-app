package app.services.dto;

/** Options du générateur de phrases de passe. */
public record PassphraseOptions(int words, String separator, boolean capitalize,
        boolean addDigit) {
}
