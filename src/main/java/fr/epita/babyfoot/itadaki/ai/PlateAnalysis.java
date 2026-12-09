package fr.epita.babyfoot.itadaki.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import fr.epita.babyfoot.itadaki.domain.FoodEstimate;
import fr.epita.babyfoot.itadaki.domain.Ingredient;
import fr.epita.babyfoot.itadaki.domain.Macros;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** Shape the model must answer with; Spring AI turns it into a JSON schema added to the prompt. */
public record PlateAnalysis(
        @JsonPropertyDescription("Nom du plat, en français")
        String dishName,
        @JsonPropertyDescription("Ingrédients visibles dans l'assiette")
        List<PlateIngredient> ingredients,
        @JsonPropertyDescription("Glucides du plat entier, en grammes")
        BigDecimal carbsGrams,
        @JsonPropertyDescription("Lipides du plat entier, en grammes")
        BigDecimal fatGrams,
        @JsonPropertyDescription("Protéines du plat entier, en grammes")
        BigDecimal proteinGrams) {

    public record PlateIngredient(
            @JsonPropertyDescription("Nom de l'ingrédient, en français")
            String name,
            @JsonPropertyDescription("Poids estimé dans l'assiette, en grammes")
            int grams) {
    }

    FoodEstimate toEstimate() {
        List<Ingredient> lines = Objects.requireNonNullElse(ingredients, List.<PlateIngredient>of()).stream()
                .map(ingredient -> new Ingredient(ingredient.name(), ingredient.grams()))
                .toList();
        return new FoodEstimate(dishName, lines, new Macros(carbsGrams, fatGrams, proteinGrams));
    }
}
