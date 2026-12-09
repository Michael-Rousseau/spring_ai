package fr.epita.babyfoot.itadaki.domain;

import java.util.List;
import java.util.Objects;

public record FoodEstimate(String dishName, List<Ingredient> ingredients, Macros macros) {

    public FoodEstimate {
        if (dishName == null || dishName.isBlank()) {
            throw new IllegalArgumentException("dish name must not be blank");
        }
        dishName = dishName.strip();
        ingredients = List.copyOf(Objects.requireNonNull(ingredients, "ingredients"));
        Objects.requireNonNull(macros, "macros");
    }
}
