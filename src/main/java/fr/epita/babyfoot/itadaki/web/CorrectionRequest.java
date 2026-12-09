package fr.epita.babyfoot.itadaki.web;

import fr.epita.babyfoot.itadaki.application.MealCorrection;
import fr.epita.babyfoot.itadaki.domain.Ingredient;
import fr.epita.babyfoot.itadaki.domain.Macros;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CorrectionRequest(
        @Schema(example = "Poulet basquaise")
        @NotBlank
        @Size(max = 255)
        String dishName,

        @Schema(description = "Glucides en grammes", example = "45.0")
        @NotNull
        @PositiveOrZero
        @DecimalMax("10000")
        BigDecimal carbsGrams,

        @Schema(description = "Lipides en grammes", example = "18.5")
        @NotNull
        @PositiveOrZero
        @DecimalMax("10000")
        BigDecimal fatGrams,

        @Schema(description = "Protéines en grammes", example = "32.0")
        @NotNull
        @PositiveOrZero
        @DecimalMax("10000")
        BigDecimal proteinGrams,

        @Schema(description = "Ingrédients corrigés. Absent : les ingrédients de l'analyse actuelle sont conservés.")
        @Size(max = 50)
        List<@Valid IngredientRequest> ingredients) {

    public record IngredientRequest(
            @Schema(example = "Riz basmati")
            @NotBlank
            @Size(max = 255)
            String name,

            @Schema(description = "Poids en grammes", example = "150")
            @PositiveOrZero
            int grams) {
    }

    MealCorrection toCorrection() {
        List<Ingredient> correctedIngredients = ingredients == null
                ? null
                : ingredients.stream().map(line -> new Ingredient(line.name(), line.grams())).toList();
        return new MealCorrection(dishName, new Macros(carbsGrams, fatGrams, proteinGrams), correctedIngredients);
    }
}
