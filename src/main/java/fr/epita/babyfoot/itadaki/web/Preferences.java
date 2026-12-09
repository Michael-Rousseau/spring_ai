package fr.epita.babyfoot.itadaki.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.io.Serializable;

/**
 * Stored as an HTTP session attribute; Spring Session JDBC writes it to H2 with Java serialization.
 */
public record Preferences(
        @Schema(description = "Objectif de calories par jour ; `null` : pas d'objectif.", example = "2000")
        @Min(500) @Max(10000)
        Integer dailyKilocalorieGoal) implements Serializable {

    static final Preferences NONE = new Preferences(null);
}
