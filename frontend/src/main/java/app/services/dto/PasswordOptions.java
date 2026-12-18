package app.services.dto;

/** Options du générateur de mots de passe. */
public record PasswordOptions(int length, boolean lowercase, boolean uppercase, boolean digits,
        boolean symbols, boolean excludeAmbiguous) {
}
