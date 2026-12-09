package fr.epita.babyfoot.itadaki.application;

import fr.epita.babyfoot.itadaki.application.view.MealDetails;
import fr.epita.babyfoot.itadaki.application.view.MealSummary;
import fr.epita.babyfoot.itadaki.domain.AnalysisSource;
import fr.epita.babyfoot.itadaki.domain.FoodEstimate;
import fr.epita.babyfoot.itadaki.domain.Meal;
import fr.epita.babyfoot.itadaki.domain.MealPhoto;
import fr.epita.babyfoot.itadaki.persistence.MealRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;

@Service
public class MealService {

    private static final Set<String> SUPPORTED_PHOTO_TYPES = Set.of("image/jpeg", "image/png");

    private final MealRepository meals;
    private final FoodAnalyzer foodAnalyzer;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public MealService(MealRepository meals, FoodAnalyzer foodAnalyzer, TransactionTemplate transactions, Clock clock) {
        this.meals = meals;
        this.foodAnalyzer = foodAnalyzer;
        this.transactions = transactions;
        this.clock = clock;
    }

    // The model call takes seconds, so it runs outside any transaction instead of holding a DB connection.
    public MealDetails analyzeNewMeal(PhotoData photo, LocalDateTime eatenAt) {
        requireSupported(photo);
        FoodEstimate estimate = foodAnalyzer.analyze(photo);
        return transactions.execute(status -> {
            Meal meal = new Meal(new MealPhoto(photo.contentType(), photo.content()), eatenAt);
            meal.recordAnalysis(AnalysisSource.AI_ANALYSIS, estimate, null, clock.instant());
            return MealDetails.of(meals.save(meal));
        });
    }

    public MealDetails reanalyze(long mealId, String userHint) {
        ReanalysisInput input = transactions.execute(status -> {
            Meal meal = meals.findWithPhotoById(mealId).orElseThrow(() -> new MealNotFoundException(mealId));
            PhotoData photo = new PhotoData(meal.photo().contentType(), meal.photo().content());
            return new ReanalysisInput(photo, meal.currentAnalysis().estimate());
        });
        FoodEstimate estimate = foodAnalyzer.reanalyze(input.photo(), input.previous(), userHint);
        return transactions.execute(status -> {
            Meal meal = findMeal(mealId);
            meal.recordAnalysis(AnalysisSource.AI_REANALYSIS, estimate, userHint, clock.instant());
            return MealDetails.of(meals.saveAndFlush(meal));
        });
    }

    @Transactional
    public MealDetails correct(long mealId, MealCorrection correction) {
        Meal meal = findMeal(mealId);
        var ingredients = Objects.requireNonNullElse(
                correction.ingredients(), meal.currentAnalysis().ingredients());
        FoodEstimate corrected = new FoodEstimate(correction.dishName(), ingredients, correction.macros());
        meal.recordAnalysis(AnalysisSource.USER_CORRECTION, corrected, null, clock.instant());
        // The new analysis only gets its id when flushed, and the response needs it.
        return MealDetails.of(meals.saveAndFlush(meal));
    }

    @Transactional(readOnly = true)
    public Page<MealSummary> history(Pageable pageable) {
        return meals.findAll(pageable).map(MealSummary::of);
    }

    @Transactional(readOnly = true)
    public MealDetails details(long mealId) {
        return MealDetails.of(findMeal(mealId));
    }

    @Transactional(readOnly = true)
    public PhotoData photo(long mealId) {
        Meal meal = meals.findWithPhotoById(mealId).orElseThrow(() -> new MealNotFoundException(mealId));
        return new PhotoData(meal.photo().contentType(), meal.photo().content());
    }

    @Transactional
    public void delete(long mealId) {
        meals.delete(findMeal(mealId));
    }

    private Meal findMeal(long mealId) {
        return meals.findById(mealId).orElseThrow(() -> new MealNotFoundException(mealId));
    }

    private static void requireSupported(PhotoData photo) {
        if (photo.content().length == 0) {
            throw new UnsupportedPhotoException("La photo est vide.");
        }
        if (!SUPPORTED_PHOTO_TYPES.contains(photo.contentType())) {
            throw new UnsupportedPhotoException(
                    "Format non supporté (" + photo.contentType() + ") : envoyez une photo JPEG ou PNG.");
        }
    }

    private record ReanalysisInput(PhotoData photo, FoodEstimate previous) {
    }
}
