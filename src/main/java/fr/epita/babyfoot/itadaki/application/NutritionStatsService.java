package fr.epita.babyfoot.itadaki.application;

import fr.epita.babyfoot.itadaki.application.view.DailyIntake;
import fr.epita.babyfoot.itadaki.application.view.FavoriteDish;
import fr.epita.babyfoot.itadaki.application.view.NutritionSummary;
import fr.epita.babyfoot.itadaki.domain.Analysis;
import fr.epita.babyfoot.itadaki.domain.Meal;
import fr.epita.babyfoot.itadaki.persistence.MealRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class NutritionStatsService {

    static final int MAX_DAYS = 366;
    private static final int MIN_MEALS_FOR_FAVORITE_DISH = 2;

    private final MealRepository meals;

    public NutritionStatsService(MealRepository meals) {
        this.meals = meals;
    }

    /** One entry per day from {@code from} to {@code to} inclusive, days without meals included as zero. */
    @Transactional(readOnly = true)
    public List<DailyIntake> dailyIntake(LocalDate from, LocalDate to) {
        requireValidRange(from, to);
        return sumByDay(from, to, mealsEatenBetween(from, to));
    }

    /** Covers the {@code days} days ending on {@code today}, today included. */
    @Transactional(readOnly = true)
    public NutritionSummary summary(LocalDate today, int days) {
        if (days < 1 || days > MAX_DAYS) {
            throw new InvalidDateRangeException("La période doit compter entre 1 et " + MAX_DAYS + " jours.");
        }
        LocalDate from = today.minusDays(days - 1L);
        List<Meal> eaten = mealsEatenBetween(from, today);
        return NutritionSummary.of(sumByDay(from, today, eaten), favoriteDish(eaten));
    }

    private List<Meal> mealsEatenBetween(LocalDate firstDay, LocalDate lastDay) {
        return meals.findEatenBetween(firstDay.atStartOfDay(), lastDay.plusDays(1).atStartOfDay());
    }

    private static List<DailyIntake> sumByDay(LocalDate from, LocalDate to, List<Meal> eaten) {
        Map<LocalDate, DailyIntake> byDay = new TreeMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            byDay.put(day, DailyIntake.empty(day));
        }
        for (Meal meal : eaten) {
            byDay.computeIfPresent(meal.eatenAt().toLocalDate(), (day, total) -> add(total, meal.currentAnalysis()));
        }
        return List.copyOf(byDay.values());
    }

    private static DailyIntake add(DailyIntake total, Analysis analysis) {
        return new DailyIntake(
                total.date(),
                total.mealCount() + 1,
                total.kilocalories() + analysis.kilocalories(),
                total.carbsGrams().add(analysis.macros().carbsGrams()),
                total.fatGrams().add(analysis.macros().fatGrams()),
                total.proteinGrams().add(analysis.macros().proteinGrams()));
    }

    /** Null when no dish was eaten at least twice; on a tie, the dish eaten most recently wins. */
    private static FavoriteDish favoriteDish(List<Meal> eatenInOrder) {
        // Keys end up ordered by most recent meal, so keeping the first of equal counts picks the latest dish.
        Map<String, Integer> countByDish = new LinkedHashMap<>();
        for (Meal meal : eatenInOrder.reversed()) {
            countByDish.merge(meal.currentAnalysis().dishName(), 1, Integer::sum);
        }

        FavoriteDish favorite = null;
        for (Map.Entry<String, Integer> dish : countByDish.entrySet()) {
            int count = dish.getValue();
            boolean isMoreFrequent = favorite == null || count > favorite.count();
            if (count >= MIN_MEALS_FOR_FAVORITE_DISH && isMoreFrequent) {
                favorite = new FavoriteDish(dish.getKey(), count);
            }
        }
        return favorite;
    }

    private static void requireValidRange(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new InvalidDateRangeException("La date de fin doit être postérieure ou égale à la date de début.");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
            throw new InvalidDateRangeException("La période ne peut pas dépasser " + MAX_DAYS + " jours.");
        }
    }
}
