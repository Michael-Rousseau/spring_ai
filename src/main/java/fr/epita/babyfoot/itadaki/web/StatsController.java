package fr.epita.babyfoot.itadaki.web;

import fr.epita.babyfoot.itadaki.application.NutritionStatsService;
import fr.epita.babyfoot.itadaki.application.view.DailyIntake;
import fr.epita.babyfoot.itadaki.application.view.NutritionSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/stats")
@Tag(name = "Statistiques", description = "Évolution de la consommation")
public class StatsController {

    private static final int DEFAULT_DAYS = 7;

    private final NutritionStatsService statsService;
    private final Clock clock;

    public StatsController(NutritionStatsService statsService, Clock clock) {
        this.statsService = statsService;
        this.clock = clock;
    }

    @Operation(summary = "Calories et macronutriments par jour",
            description = "Un élément par jour de la période, y compris les jours sans repas (à 0). "
                    + "Chaque repas compte pour son analyse actuelle.")
    @GetMapping("/daily")
    public List<DailyIntake> daily(
            @Parameter(description = "Premier jour inclus. Par défaut : 6 jours avant `to`.", example = "2026-12-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Dernier jour inclus. Par défaut : aujourd'hui.", example = "2026-12-07")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate lastDay = to != null ? to : LocalDate.now(clock);
        LocalDate firstDay = from != null ? from : lastDay.minusDays(DEFAULT_DAYS - 1);
        return statsService.dailyIntake(firstDay, lastDay);
    }

    @Operation(summary = "Résumé : aujourd'hui et les derniers jours",
            description = "Sur les `days` derniers jours, aujourd'hui inclus : nombre de repas, calories et "
                    + "macronutriments cumulés, moyenne de calories par jour ayant au moins un repas (un jour sans "
                    + "photo n'est pas compté comme un jour de jeûne) et plat le plus fréquent, `null` si aucun "
                    + "plat n'a été mangé deux fois. `today` détaille la journée en cours.")
    @GetMapping("/summary")
    public NutritionSummary summary(
            @Parameter(description = "Nombre de jours de la période, aujourd'hui inclus (1 à 366). Par défaut : 7.",
                    example = "7")
            @RequestParam(required = false) Integer days) {
        return statsService.summary(LocalDate.now(clock), days != null ? days : DEFAULT_DAYS);
    }
}
