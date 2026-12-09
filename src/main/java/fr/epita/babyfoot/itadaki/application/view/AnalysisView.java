package fr.epita.babyfoot.itadaki.application.view;

import fr.epita.babyfoot.itadaki.domain.Analysis;
import fr.epita.babyfoot.itadaki.domain.AnalysisSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AnalysisView(
        long id,
        AnalysisSource source,
        String dishName,
        List<IngredientView> ingredients,
        BigDecimal carbsGrams,
        BigDecimal fatGrams,
        BigDecimal proteinGrams,
        int kilocalories,
        String userHint,
        Instant createdAt) {

    public static AnalysisView of(Analysis analysis) {
        return new AnalysisView(
                analysis.id(),
                analysis.source(),
                analysis.dishName(),
                analysis.ingredients().stream().map(IngredientView::of).toList(),
                analysis.macros().carbsGrams(),
                analysis.macros().fatGrams(),
                analysis.macros().proteinGrams(),
                analysis.kilocalories(),
                analysis.userHint(),
                analysis.createdAt());
    }
}
