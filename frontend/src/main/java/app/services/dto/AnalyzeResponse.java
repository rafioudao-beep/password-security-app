package app.services.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** Résultat de {@code POST /api/v2/analyze}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AnalyzeResponse(
        int score,
        String level,
        @JsonProperty("guesses_log10") double guessesLog10,
        @JsonProperty("crack_times") CrackTimes crackTimes,
        List<PatternMatch> matches,
        Feedback feedback) {
}
