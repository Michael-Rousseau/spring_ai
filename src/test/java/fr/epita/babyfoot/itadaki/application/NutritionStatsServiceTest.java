package fr.epita.babyfoot.itadaki.application;

import fr.epita.babyfoot.itadaki.application.view.DailyIntake;
import fr.epita.babyfoot.itadaki.application.view.FavoriteDish;
import fr.epita.babyfoot.itadaki.application.view.NutritionSummary;
import fr.epita.babyfoot.itadaki.persistence.MealRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.util.List;

import static fr.epita.babyfoot.itadaki.TestData.JPEG_PHOTO;
import static fr.epita.babyfoot.itadaki.TestData.estimate;
import static fr.epita.babyfoot.itadaki.TestData.macros;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class NutritionStatsServiceTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);

    @Autowired
    private NutritionStatsService statsService;

    @Autowired
    private MealService mealService;

    @Autowired
    private MealRepository mealRepository;

    @MockitoBean
    private FoodAnalyzer foodAnalyzer;

    @BeforeEach
    void emptyDatabase() {
        mealRepository.deleteAll();
        when(foodAnalyzer.analyze(any())).thenReturn(estimate("Pâtes", 100, 10, 20));
    }

    @Test
    void sumsEachDayFromTheCurrentAnalysisOfEveryMeal() {
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.atTime(12, 0));
        long dinnerId = mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.atTime(20, 0)).id();
        mealService.correct(dinnerId, new MealCorrection("Soupe", macros(20, 5, 5), null));

        DailyIntake monday = statsService.dailyIntake(MONDAY, MONDAY).getFirst();

        int pasta = 100 * 4 + 10 * 9 + 20 * 4;
        int soup = 20 * 4 + 5 * 9 + 5 * 4;
        assertThat(monday.mealCount()).isEqualTo(2);
        assertThat(monday.kilocalories()).isEqualTo(pasta + soup);
        assertThat(monday.carbsGrams()).isEqualByComparingTo("120");
    }

    @Test
    void returnsEveryDayOfTheRangeIncludingDaysWithoutMeals() {
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.plusDays(2).atTime(13, 0));

        List<DailyIntake> week = statsService.dailyIntake(MONDAY, MONDAY.plusDays(6));

        assertThat(week).hasSize(7);
        assertThat(week).extracting(DailyIntake::date).first().isEqualTo(MONDAY);
        assertThat(week).extracting(DailyIntake::mealCount).containsExactly(0, 0, 1, 0, 0, 0, 0);
    }

    @Test
    void ignoresMealsOutsideTheRange() {
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.minusDays(1).atTime(23, 59));
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.plusDays(1).atStartOfDay());

        assertThat(statsService.dailyIntake(MONDAY, MONDAY).getFirst().mealCount()).isZero();
    }

    @Test
    void rejectsRangeEndingBeforeItStarts() {
        assertThatThrownBy(() -> statsService.dailyIntake(MONDAY, MONDAY.minusDays(1)))
                .isInstanceOf(InvalidDateRangeException.class);
    }

    @Test
    void rejectsRangeLongerThanAYear() {
        assertThatThrownBy(() -> statsService.dailyIntake(MONDAY, MONDAY.plusDays(NutritionStatsService.MAX_DAYS)))
                .isInstanceOf(InvalidDateRangeException.class);
    }

    @Test
    void summaryTotalsThePeriodAndAveragesOverDaysWithMeals() {
        LocalDate sunday = MONDAY.plusDays(6);
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.minusDays(1).atTime(23, 59));
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.atTime(12, 0));
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.atTime(20, 0));
        long sundayLunchId = mealService.analyzeNewMeal(JPEG_PHOTO, sunday.atTime(12, 30)).id();
        mealService.correct(sundayLunchId, new MealCorrection("Soupe", macros(20, 5, 5), null));

        NutritionSummary summary = statsService.summary(sunday, 7);

        int pasta = 100 * 4 + 10 * 9 + 20 * 4;
        int soup = 20 * 4 + 5 * 9 + 5 * 4;
        assertThat(summary.from()).isEqualTo(MONDAY);
        assertThat(summary.to()).isEqualTo(sunday);
        assertThat(summary.mealCount()).isEqualTo(3);
        assertThat(summary.daysWithMeals()).isEqualTo(2);
        assertThat(summary.kilocalories()).isEqualTo(2 * pasta + soup);
        assertThat(summary.averageDailyKilocalories()).isEqualTo(643);
        assertThat(summary.carbsGrams()).isEqualByComparingTo("220");
        assertThat(summary.today().mealCount()).isEqualTo(1);
        assertThat(summary.today().kilocalories()).isEqualTo(soup);
    }

    @Test
    void summaryFavoriteDishIsTheMostFrequentAndTheLatestEatenOnATie() {
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.atTime(12, 0));
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.plusDays(1).atTime(12, 0));
        when(foodAnalyzer.analyze(any())).thenReturn(estimate("Soupe", 20, 5, 5));
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.plusDays(2).atTime(12, 0));
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.plusDays(3).atTime(12, 0));

        NutritionSummary summary = statsService.summary(MONDAY.plusDays(6), 7);

        assertThat(summary.favoriteDish()).isEqualTo(new FavoriteDish("Soupe", 2));
    }

    @Test
    void summaryHasNoFavoriteDishWhenNoDishWasEatenTwice() {
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.atTime(12, 0));
        when(foodAnalyzer.analyze(any())).thenReturn(estimate("Soupe", 20, 5, 5));
        mealService.analyzeNewMeal(JPEG_PHOTO, MONDAY.atTime(20, 0));

        NutritionSummary summary = statsService.summary(MONDAY, 7);

        assertThat(summary.favoriteDish()).isNull();
        assertThat(summary.mealCount()).isEqualTo(2);
    }

    @Test
    void summaryOfAnEmptyPeriodIsZero() {
        NutritionSummary summary = statsService.summary(MONDAY, 7);

        assertThat(summary.mealCount()).isZero();
        assertThat(summary.averageDailyKilocalories()).isZero();
        assertThat(summary.carbsGrams()).isEqualByComparingTo("0");
        assertThat(summary.favoriteDish()).isNull();
    }

    @Test
    void summaryRejectsPeriodsOutsideOneDayToAYear() {
        assertThatThrownBy(() -> statsService.summary(MONDAY, 0)).isInstanceOf(InvalidDateRangeException.class);
        assertThatThrownBy(() -> statsService.summary(MONDAY, NutritionStatsService.MAX_DAYS + 1))
                .isInstanceOf(InvalidDateRangeException.class);
    }
}
