package app.services.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** Avertissement principal et suggestions. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Feedback(String warning, List<String> suggestions) {
}
