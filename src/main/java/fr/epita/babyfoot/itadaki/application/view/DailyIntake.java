package fr.epita.babyfoot.itadaki.application.view;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyIntake(
        LocalDate date,
        int mealCount,
        int kilocalories,
        BigDecimal carbsGrams,
        BigDecimal fatGrams,
        BigDecimal proteinGrams) {

    public static DailyIntake empty(LocalDate date) {
        return new DailyIntake(date, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
