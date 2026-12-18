package app.services.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Temps de cassage pour les quatre scénarios d'attaque. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CrackTimes(
        @JsonProperty("online_throttled") CrackTime onlineThrottled,
        @JsonProperty("online_unthrottled") CrackTime onlineUnthrottled,
        @JsonProperty("offline_slow") CrackTime offlineSlow,
        @JsonProperty("offline_fast") CrackTime offlineFast) {
}
