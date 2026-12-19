package app.services.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Set;

/** Résultat de {@code POST /api/v2/breach}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BreachResponse(String status, int count) {

    public static final String FOUND = "found";
    public static final String NOT_FOUND = "not_found";
    public static final String UNAVAILABLE = "unavailable";
    private static final Set<String> STATUSES = Set.of(FOUND, NOT_FOUND, UNAVAILABLE);

    public boolean found() {
        return FOUND.equals(status);
    }

    /** Vrai si le statut est connu et le nombre cohérent. */
    public boolean isValid() {
        return status != null && STATUSES.contains(status) && count >= 0;
    }
}
