package fr.epita.babyfoot.itadaki.application;

import fr.epita.babyfoot.itadaki.domain.Ingredient;
import fr.epita.babyfoot.itadaki.domain.Macros;

import java.util.List;

/**
 * Values typed by the user. A null ingredient list keeps the ingredients of the current analysis,
 * so correcting only the dish name or the macros does not wipe them.
 */
public record MealCorrection(String dishName, Macros macros, List<Ingredient> ingredients) {
}
