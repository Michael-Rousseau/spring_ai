package fr.epita.babyfoot.itadaki.application.view;

import fr.epita.babyfoot.itadaki.domain.Ingredient;

public record IngredientView(String name, int grams) {

    public static IngredientView of(Ingredient ingredient) {
        return new IngredientView(ingredient.name(), ingredient.grams());
    }
}
