package fr.epita.babyfoot.itadaki.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

@RestController
@RequestMapping("/api/preferences")
@Tag(name = "Préférences", description = "Réglages propres à chaque navigateur, gardés dans sa session HTTP. "
        + "Spring Session JDBC stocke les sessions dans H2 (tables SPRING_SESSION et SPRING_SESSION_ATTRIBUTES) : "
        + "elles survivent au redémarrage de l'application.")
public class PreferencesController {

    static final String SESSION_ATTRIBUTE = "preferences";

    @Operation(summary = "Préférences de ce navigateur",
            description = "Lit la session sans en créer : un navigateur sans session n'a pas d'objectif.")
    @GetMapping
    public Preferences getPreferences(
            @Parameter(hidden = true) @SessionAttribute(name = SESSION_ATTRIBUTE, required = false) Preferences preferences) {
        return preferences != null ? preferences : Preferences.NONE;
    }

    @Operation(summary = "Enregistrer les préférences",
            description = "Remplace les préférences de ce navigateur ; `dailyKilocalorieGoal` à `null` retire l'objectif. "
                    + "Crée la session et son cookie `SESSION` si besoin.")
    @ApiResponse(responseCode = "200", description = "Préférences enregistrées")
    @ApiResponse(responseCode = "400", description = "Objectif hors de 500 à 10 000 kcal",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @PutMapping
    public Preferences savePreferences(@Valid @RequestBody Preferences preferences, HttpSession session) {
        session.setAttribute(SESSION_ATTRIBUTE, preferences);
        return preferences;
    }
}
