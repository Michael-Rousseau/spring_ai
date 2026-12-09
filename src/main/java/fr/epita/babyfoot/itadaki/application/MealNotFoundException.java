package fr.epita.babyfoot.itadaki.application;

public class MealNotFoundException extends RuntimeException {

    public MealNotFoundException(long mealId) {
        super("Repas " + mealId + " introuvable.");
    }
}
