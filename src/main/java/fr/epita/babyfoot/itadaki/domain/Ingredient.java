package fr.epita.babyfoot.itadaki.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Objects;

@Embeddable
public class Ingredient {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "grams", nullable = false)
    private int grams;

    protected Ingredient() {
    }

    public Ingredient(String name, int grams) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("ingredient name must not be blank");
        }
        if (grams < 0) {
            throw new IllegalArgumentException("ingredient grams must not be negative: " + grams);
        }
        this.name = name.strip();
        this.grams = grams;
    }

    public String name() {
        return name;
    }

    public int grams() {
        return grams;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Ingredient ingredient && grams == ingredient.grams && name.equals(ingredient.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, grams);
    }
}
