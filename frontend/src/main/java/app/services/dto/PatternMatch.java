package app.services.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Motif trouvé dans le mot de passe ; i et j sont des indices de points de code, inclus. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PatternMatch(
        String pattern,
        int i,
        int j,
        String token,
        String label,
        @JsonProperty("guesses_log10") double guessesLog10) {
}
