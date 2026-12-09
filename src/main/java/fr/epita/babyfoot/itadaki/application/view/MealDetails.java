package fr.epita.babyfoot.itadaki.application.view;

import fr.epita.babyfoot.itadaki.domain.Meal;

import java.time.LocalDateTime;
import java.util.List;

public record MealDetails(long id, LocalDateTime eatenAt, AnalysisView current, List<AnalysisView> analyses) {

    public static MealDetails of(Meal meal) {
        return new MealDetails(
                meal.id(),
                meal.eatenAt(),
                AnalysisView.of(meal.currentAnalysis()),
                meal.analyses().stream().map(AnalysisView::of).toList());
    }
}
