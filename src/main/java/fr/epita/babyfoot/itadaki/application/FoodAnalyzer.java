package fr.epita.babyfoot.itadaki.application;

import fr.epita.babyfoot.itadaki.domain.FoodEstimate;

/**
 * Port to the model that looks at a plate photo. The application only depends on this interface;
 * {@code ai.SpringAiFoodAnalyzer} implements it with Spring AI, and tests replace it with a mock.
 *
 * <p>Implementations estimate the dish name, the visible ingredients and the macronutrients in grams.
 * They do not compute calories: {@link fr.epita.babyfoot.itadaki.domain.Macros#kilocalories()} does,
 * so the total always matches the macronutrients.
 *
 * <p>A call can take several seconds; {@link MealService} makes it outside any database transaction.
 * Photos are already checked to be JPEG or PNG; implementations may resize them before sending.
 */
public interface FoodAnalyzer {

    /**
     * First analysis of a plate.
     *
     * @param photo the plate photo, as uploaded
     * @return the estimate; for a photo without food, implementations are expected to name the dish
     *         "Aucun aliment détecté" with zero macronutrients rather than fail
     * @throws FoodAnalysisException if the model cannot be reached or its answer is incomplete or invalid
     */
    FoodEstimate analyze(PhotoData photo);

    /**
     * New analysis after the user said the previous one was wrong.
     *
     * @param photo    the same plate photo
     * @param previous the estimate the user rejected, so the model knows what to change
     * @param userHint the user's correction ("ce n'est pas du poulet mais du tofu"), passed on as written
     * @return the new estimate
     * @throws FoodAnalysisException if the model cannot be reached or its answer is incomplete or invalid
     */
    FoodEstimate reanalyze(PhotoData photo, FoodEstimate previous, String userHint);
}
