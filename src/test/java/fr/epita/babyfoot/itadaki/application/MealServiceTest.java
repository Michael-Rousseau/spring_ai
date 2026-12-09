package fr.epita.babyfoot.itadaki.application;

import fr.epita.babyfoot.itadaki.application.view.MealDetails;
import fr.epita.babyfoot.itadaki.application.view.MealSummary;
import fr.epita.babyfoot.itadaki.domain.AnalysisSource;
import fr.epita.babyfoot.itadaki.domain.FoodEstimate;
import fr.epita.babyfoot.itadaki.domain.Ingredient;
import fr.epita.babyfoot.itadaki.persistence.MealRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.List;

import static fr.epita.babyfoot.itadaki.TestData.JPEG_PHOTO;
import static fr.epita.babyfoot.itadaki.TestData.estimate;
import static fr.epita.babyfoot.itadaki.TestData.macros;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class MealServiceTest {

    private static final LocalDateTime LUNCH = LocalDateTime.of(2026, 12, 8, 12, 30);
    private static final FoodEstimate CHICKEN_RICE =
            estimate("Poulet riz", 60, 15, 35, new Ingredient("Poulet", 150), new Ingredient("Riz", 180));

    @Autowired
    private MealService mealService;

    @Autowired
    private MealRepository mealRepository;

    @MockitoBean
    private FoodAnalyzer foodAnalyzer;

    @BeforeEach
    void emptyDatabase() {
        mealRepository.deleteAll();
    }

    @Test
    void storesNewMealWithAiAnalysisAndCaloriesComputedFromMacros() {
        when(foodAnalyzer.analyze(JPEG_PHOTO)).thenReturn(CHICKEN_RICE);

        MealDetails meal = mealService.analyzeNewMeal(JPEG_PHOTO, LUNCH);

        assertThat(meal.eatenAt()).isEqualTo(LUNCH);
        assertThat(meal.current().source()).isEqualTo(AnalysisSource.AI_ANALYSIS);
        assertThat(meal.current().dishName()).isEqualTo("Poulet riz");
        assertThat(meal.current().kilocalories()).isEqualTo(60 * 4 + 15 * 9 + 35 * 4);
        assertThat(meal.current().ingredients()).extracting("name").containsExactly("Poulet", "Riz");
        assertThat(mealService.photo(meal.id()).content()).isEqualTo(JPEG_PHOTO.content());
    }

    @Test
    void rejectsNonImagePhotoWithoutCallingTheModel() {
        PhotoData pdf = new PhotoData("application/pdf", new byte[]{1});

        assertThatThrownBy(() -> mealService.analyzeNewMeal(pdf, LUNCH)).isInstanceOf(UnsupportedPhotoException.class);
        verifyNoInteractions(foodAnalyzer);
    }

    @Test
    void storesNothingWhenTheModelFails() {
        when(foodAnalyzer.analyze(any())).thenThrow(new FoodAnalysisException("timeout"));

        assertThatThrownBy(() -> mealService.analyzeNewMeal(JPEG_PHOTO, LUNCH)).isInstanceOf(FoodAnalysisException.class);
        assertThat(mealRepository.count()).isZero();
    }

    @Test
    void reanalysisSendsPhotoPreviousEstimateAndHintAndBecomesCurrent() {
        when(foodAnalyzer.analyze(any())).thenReturn(CHICKEN_RICE);
        long mealId = mealService.analyzeNewMeal(JPEG_PHOTO, LUNCH).id();
        FoodEstimate tofuRice = estimate("Tofu riz complet", 65, 12, 20, new Ingredient("Tofu", 150));
        when(foodAnalyzer.reanalyze(any(), any(), eq("C'est du tofu"))).thenReturn(tofuRice);

        MealDetails meal = mealService.reanalyze(mealId, "C'est du tofu");

        ArgumentCaptor<PhotoData> photo = ArgumentCaptor.forClass(PhotoData.class);
        ArgumentCaptor<FoodEstimate> previous = ArgumentCaptor.forClass(FoodEstimate.class);
        verify(foodAnalyzer).reanalyze(photo.capture(), previous.capture(), eq("C'est du tofu"));
        assertThat(photo.getValue().content()).isEqualTo(JPEG_PHOTO.content());
        assertThat(previous.getValue().dishName()).isEqualTo("Poulet riz");

        assertThat(meal.current().source()).isEqualTo(AnalysisSource.AI_REANALYSIS);
        assertThat(meal.current().dishName()).isEqualTo("Tofu riz complet");
        assertThat(meal.current().userHint()).isEqualTo("C'est du tofu");
        assertThat(meal.analyses()).extracting("dishName").containsExactly("Poulet riz", "Tofu riz complet");
    }

    @Test
    void correctionWithoutIngredientsKeepsCurrentOnesAndRecomputesCalories() {
        when(foodAnalyzer.analyze(any())).thenReturn(CHICKEN_RICE);
        long mealId = mealService.analyzeNewMeal(JPEG_PHOTO, LUNCH).id();

        MealDetails meal = mealService.correct(mealId, new MealCorrection("Poulet basquaise", macros(40, 10, 30), null));

        assertThat(meal.current().source()).isEqualTo(AnalysisSource.USER_CORRECTION);
        assertThat(meal.current().dishName()).isEqualTo("Poulet basquaise");
        assertThat(meal.current().kilocalories()).isEqualTo(40 * 4 + 10 * 9 + 30 * 4);
        assertThat(meal.current().ingredients()).extracting("name").containsExactly("Poulet", "Riz");
        assertThat(meal.analyses()).hasSize(2);
    }

    @Test
    void correctionWithIngredientsReplacesThem() {
        when(foodAnalyzer.analyze(any())).thenReturn(CHICKEN_RICE);
        long mealId = mealService.analyzeNewMeal(JPEG_PHOTO, LUNCH).id();

        MealDetails meal = mealService.correct(mealId,
                new MealCorrection("Salade", macros(10, 5, 3), List.of(new Ingredient("Laitue", 80))));

        assertThat(meal.current().ingredients()).extracting("name").containsExactly("Laitue");
    }

    @Test
    void historyListsLatestMealsFirstWithTheirCurrentAnalysis() {
        when(foodAnalyzer.analyze(any())).thenReturn(CHICKEN_RICE);
        mealService.analyzeNewMeal(JPEG_PHOTO, LUNCH.minusDays(1));
        long latestId = mealService.analyzeNewMeal(JPEG_PHOTO, LUNCH).id();
        mealService.correct(latestId, new MealCorrection("Poulet curry", macros(50, 20, 30), null));

        List<MealSummary> history = mealService.history(
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "eatenAt"))).getContent();

        assertThat(history).extracting(MealSummary::id).first().isEqualTo(latestId);
        assertThat(history.getFirst().dishName()).isEqualTo("Poulet curry");
        assertThat(history.getFirst().analysisCount()).isEqualTo(2);
        assertThat(history).hasSize(2);
    }

    @Test
    void deletedMealIsGone() {
        when(foodAnalyzer.analyze(any())).thenReturn(CHICKEN_RICE);
        long mealId = mealService.analyzeNewMeal(JPEG_PHOTO, LUNCH).id();

        mealService.delete(mealId);

        assertThatThrownBy(() -> mealService.details(mealId)).isInstanceOf(MealNotFoundException.class);
        assertThat(mealRepository.count()).isZero();
    }

    @Test
    void unknownMealIsReportedAsNotFound() {
        assertThatThrownBy(() -> mealService.reanalyze(999_999, "hint")).isInstanceOf(MealNotFoundException.class);
        verifyNoInteractions(foodAnalyzer);
    }
}
