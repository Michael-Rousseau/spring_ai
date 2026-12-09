package fr.epita.babyfoot.itadaki.web;

import fr.epita.babyfoot.itadaki.application.FoodAnalysisException;
import fr.epita.babyfoot.itadaki.application.MealCorrection;
import fr.epita.babyfoot.itadaki.application.MealNotFoundException;
import fr.epita.babyfoot.itadaki.application.MealService;
import fr.epita.babyfoot.itadaki.application.NutritionStatsService;
import fr.epita.babyfoot.itadaki.application.PhotoData;
import fr.epita.babyfoot.itadaki.application.UnsupportedPhotoException;
import fr.epita.babyfoot.itadaki.application.view.AnalysisView;
import fr.epita.babyfoot.itadaki.application.view.DailyIntake;
import fr.epita.babyfoot.itadaki.application.view.FavoriteDish;
import fr.epita.babyfoot.itadaki.application.view.MealDetails;
import fr.epita.babyfoot.itadaki.application.view.NutritionSummary;
import fr.epita.babyfoot.itadaki.domain.AnalysisSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {MealController.class, StatsController.class})
class MealControllerTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final Instant NOW = LocalDateTime.of(2026, 12, 8, 19, 45).atZone(PARIS).toInstant();
    private static final MockMultipartFile JPEG =
            new MockMultipartFile("photo", "plat.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[]{1, 2, 3});
    private static final MealDetails MEAL = new MealDetails(42, LocalDateTime.of(2026, 12, 8, 12, 30),
            new AnalysisView(7, AnalysisSource.AI_ANALYSIS, "Poulet riz", List.of(),
                    new BigDecimal("60.0"), new BigDecimal("15.0"), new BigDecimal("35.0"), 535, null, NOW),
            List.of());

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, PARIS);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MealService mealService;

    @MockitoBean
    private NutritionStatsService statsService;

    @Test
    void uploadAnalysesPhotoAndPointsToTheNewMeal() throws Exception {
        when(mealService.analyzeNewMeal(any(), any())).thenReturn(MEAL);

        mockMvc.perform(multipart("/api/meals").file(JPEG).param("eatenAt", "2026-12-08T12:30"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/meals/42"))
                .andExpect(jsonPath("$.current.dishName").value("Poulet riz"))
                .andExpect(jsonPath("$.current.kilocalories").value(535));

        ArgumentCaptor<PhotoData> photo = ArgumentCaptor.forClass(PhotoData.class);
        verify(mealService).analyzeNewMeal(photo.capture(), eq(LocalDateTime.of(2026, 12, 8, 12, 30)));
        assertThat(photo.getValue().contentType()).isEqualTo("image/jpeg");
        assertThat(photo.getValue().content()).containsExactly(1, 2, 3);
    }

    @Test
    void uploadWithoutDateUsesCurrentTime() throws Exception {
        when(mealService.analyzeNewMeal(any(), any())).thenReturn(MEAL);

        mockMvc.perform(multipart("/api/meals").file(JPEG)).andExpect(status().isCreated());

        verify(mealService).analyzeNewMeal(any(), eq(LocalDateTime.of(2026, 12, 8, 19, 45)));
    }

    @Test
    void uploadWithoutPhotoIsBadRequest() throws Exception {
        mockMvc.perform(multipart("/api/meals"))
                .andExpect(status().isBadRequest());

        verify(mealService, never()).analyzeNewMeal(any(), any());
    }

    @Test
    void unsupportedPhotoIsReportedAs415Problem() throws Exception {
        when(mealService.analyzeNewMeal(any(), any())).thenThrow(new UnsupportedPhotoException("JPEG ou PNG"));

        mockMvc.perform(multipart("/api/meals").file(JPEG))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Photo non supportée"));
    }

    @Test
    void modelFailureIsReportedAs502Problem() throws Exception {
        when(mealService.analyzeNewMeal(any(), any())).thenThrow(new FoodAnalysisException("Connection refused"));

        mockMvc.perform(multipart("/api/meals").file(JPEG))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("Connection refused"));
    }

    @Test
    void unknownMealIs404Problem() throws Exception {
        when(mealService.details(99)).thenThrow(new MealNotFoundException(99));

        mockMvc.perform(get("/api/meals/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(containsString("99")));
    }

    @Test
    void reanalysisPassesTheHint() throws Exception {
        when(mealService.reanalyze(42, "C'est du tofu")).thenReturn(MEAL);

        mockMvc.perform(post("/api/meals/42/reanalysis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hint\": \"C'est du tofu\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void reanalysisWithBlankHintIsRejectedBeforeCallingTheModel() throws Exception {
        mockMvc.perform(post("/api/meals/42/reanalysis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hint\": \"  \"}"))
                .andExpect(status().isBadRequest());

        verify(mealService, never()).reanalyze(anyLong(), anyString());
    }

    @Test
    void correctionIsPassedAsMacrosAndKeepsIngredientsWhenAbsent() throws Exception {
        when(mealService.correct(eq(42L), any())).thenReturn(MEAL);

        mockMvc.perform(post("/api/meals/42/corrections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dishName": "Poulet basquaise", "carbsGrams": 40, "fatGrams": 10.5, "proteinGrams": 30}"""))
                .andExpect(status().isOk());

        ArgumentCaptor<MealCorrection> correction = ArgumentCaptor.forClass(MealCorrection.class);
        verify(mealService).correct(eq(42L), correction.capture());
        assertThat(correction.getValue().dishName()).isEqualTo("Poulet basquaise");
        assertThat(correction.getValue().macros().fatGrams()).isEqualByComparingTo("10.5");
        assertThat(correction.getValue().ingredients()).isNull();
    }

    @Test
    void correctionWithAnInvalidIngredientIsRejected() throws Exception {
        mockMvc.perform(post("/api/meals/42/corrections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dishName": "Riz", "carbsGrams": 40, "fatGrams": 1, "proteinGrams": 4,
                                 "ingredients": [{"name": " ", "grams": -5}]}"""))
                .andExpect(status().isBadRequest());

        verify(mealService, never()).correct(anyLong(), any());
    }

    @Test
    void correctionWithNegativeGramsIsRejected() throws Exception {
        mockMvc.perform(post("/api/meals/42/corrections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dishName": "Salade", "carbsGrams": -1, "fatGrams": 1, "proteinGrams": 1}"""))
                .andExpect(status().isBadRequest());

        verify(mealService, never()).correct(anyLong(), any());
    }

    @Test
    void photoIsServedWithItsContentType() throws Exception {
        when(mealService.photo(42)).thenReturn(new PhotoData("image/png", new byte[]{9, 8, 7}));

        mockMvc.perform(get("/api/meals/42/photo"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(new byte[]{9, 8, 7}));
    }

    @Test
    void dailyStatsDefaultToTheLastSevenDays() throws Exception {
        when(statsService.dailyIntake(any(), any())).thenReturn(List.of());

        mockMvc.perform(get("/api/stats/daily")).andExpect(status().isOk());

        verify(statsService).dailyIntake(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 8));
    }

    @Test
    void summaryCoversTheLastSevenDaysEndingTodayByDefault() throws Exception {
        LocalDate today = LocalDate.of(2026, 12, 8);
        NutritionSummary summary = NutritionSummary.of(
                List.of(DailyIntake.empty(today.minusDays(1)), DailyIntake.empty(today)), new FavoriteDish("Ramen", 2));
        when(statsService.summary(any(), anyInt())).thenReturn(summary);

        mockMvc.perform(get("/api/stats/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.today.date").value("2026-12-08"))
                .andExpect(jsonPath("$.favoriteDish.name").value("Ramen"))
                .andExpect(jsonPath("$.favoriteDish.count").value(2));

        verify(statsService).summary(today, 7);
    }

    @Test
    void summaryPassesTheRequestedNumberOfDays() throws Exception {
        LocalDate today = LocalDate.of(2026, 12, 8);
        when(statsService.summary(any(), anyInt())).thenReturn(NutritionSummary.of(List.of(DailyIntake.empty(today)), null));

        mockMvc.perform(get("/api/stats/summary").param("days", "30")).andExpect(status().isOk());

        verify(statsService).summary(today, 30);
    }
}
