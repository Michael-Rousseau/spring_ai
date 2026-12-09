package fr.epita.babyfoot.itadaki.application.view;

import fr.epita.babyfoot.itadaki.domain.Analysis;
import fr.epita.babyfoot.itadaki.domain.Meal;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MealSummary(
        long id,
        LocalDateTime eatenAt,
        String dishName,
        int kilocalories,
        BigDecimal carbsGrams,
        BigDecimal fatGrams,
        BigDecimal proteinGrams,
        int analysisCount) {

    public static MealSummary of(Meal meal) {
        Analysis current = meal.currentAnalysis();
        return new MealSummary(
                meal.id(),
                meal.eatenAt(),
                current.dishName(),
                current.kilocalories(),
                current.macros().carbsGrams(),
                current.macros().fatGrams(),
                current.macros().proteinGrams(),
                meal.analyses().size());
    }
}
