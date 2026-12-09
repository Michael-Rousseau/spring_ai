package fr.epita.babyfoot.itadaki.application.view;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

/**
 * Totals over a period ending today. {@code favoriteDish} is null when no dish was eaten twice.
 */
public record NutritionSummary(
        LocalDate from,
        LocalDate to,
        DailyIntake today,
        int mealCount,
        int daysWithMeals,
        int kilocalories,
        int averageDailyKilocalories,
        BigDecimal carbsGrams,
        BigDecimal fatGrams,
        BigDecimal proteinGrams,
        FavoriteDish favoriteDish) {

    /** {@code days} runs from the first to the last day of the period, one entry per day. */
    public static NutritionSummary of(List<DailyIntake> days, FavoriteDish favoriteDish) {
        int daysWithMeals = (int) days.stream().filter(day -> day.mealCount() > 0).count();
        int kilocalories = days.stream().mapToInt(DailyIntake::kilocalories).sum();
        return new NutritionSummary(
                days.getFirst().date(),
                days.getLast().date(),
                days.getLast(),
                days.stream().mapToInt(DailyIntake::mealCount).sum(),
                daysWithMeals,
                kilocalories,
                averagePerDayWithMeals(kilocalories, daysWithMeals),
                sum(days, DailyIntake::carbsGrams),
                sum(days, DailyIntake::fatGrams),
                sum(days, DailyIntake::proteinGrams),
                favoriteDish);
    }

    // A day without a photo is a day the user did not log, not a day without eating:
    // counting it would pull the average down.
    private static int averagePerDayWithMeals(int kilocalories, int daysWithMeals) {
        if (daysWithMeals == 0) {
            return 0;
        }
        return BigDecimal.valueOf(kilocalories)
                .divide(BigDecimal.valueOf(daysWithMeals), 0, RoundingMode.HALF_UP)
                .intValueExact();
    }

    private static BigDecimal sum(List<DailyIntake> days, Function<DailyIntake, BigDecimal> grams) {
        return days.stream().map(grams).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
