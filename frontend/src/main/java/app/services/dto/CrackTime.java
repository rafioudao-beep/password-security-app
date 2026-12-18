package app.services.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Durée estimée en secondes et son affichage en ordre de grandeur. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CrackTime(double seconds, String display) {
}
