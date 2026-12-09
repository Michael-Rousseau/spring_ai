package fr.epita.babyfoot.itadaki.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Embeddable
public class Macros {

    // Atwater general factors, in kcal per gram.
    private static final BigDecimal KCAL_PER_GRAM_CARBS = BigDecimal.valueOf(4);
    private static final BigDecimal KCAL_PER_GRAM_PROTEIN = BigDecimal.valueOf(4);
    private static final BigDecimal KCAL_PER_GRAM_FAT = BigDecimal.valueOf(9);

    @Column(nullable = false, precision = 7, scale = 1)
    private BigDecimal carbsGrams;

    @Column(nullable = false, precision = 7, scale = 1)
    private BigDecimal fatGrams;

    @Column(nullable = false, precision = 7, scale = 1)
    private BigDecimal proteinGrams;

    protected Macros() {
    }

    public Macros(BigDecimal carbsGrams, BigDecimal fatGrams, BigDecimal proteinGrams) {
        this.carbsGrams = toGrams(carbsGrams, "carbs");
        this.fatGrams = toGrams(fatGrams, "fat");
        this.proteinGrams = toGrams(proteinGrams, "protein");
    }

    private static BigDecimal toGrams(BigDecimal grams, String nutrient) {
        if (grams == null) {
            throw new IllegalArgumentException(nutrient + " grams are missing");
        }
        if (grams.signum() < 0) {
            throw new IllegalArgumentException(nutrient + " grams must not be negative: " + grams);
        }
        return grams.setScale(1, RoundingMode.HALF_UP);
    }

    // Computed here rather than trusted from the model, so calories always match the macros shown.
    public int kilocalories() {
        return carbsGrams.multiply(KCAL_PER_GRAM_CARBS)
                .add(proteinGrams.multiply(KCAL_PER_GRAM_PROTEIN))
                .add(fatGrams.multiply(KCAL_PER_GRAM_FAT))
                .setScale(0, RoundingMode.HALF_UP)
                .intValueExact();
    }

    public BigDecimal carbsGrams() {
        return carbsGrams;
    }

    public BigDecimal fatGrams() {
        return fatGrams;
    }

    public BigDecimal proteinGrams() {
        return proteinGrams;
    }
}
