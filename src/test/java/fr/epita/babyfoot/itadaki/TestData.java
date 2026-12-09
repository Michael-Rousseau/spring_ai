package fr.epita.babyfoot.itadaki;

import fr.epita.babyfoot.itadaki.application.PhotoData;
import fr.epita.babyfoot.itadaki.domain.FoodEstimate;
import fr.epita.babyfoot.itadaki.domain.Ingredient;
import fr.epita.babyfoot.itadaki.domain.Macros;

import java.math.BigDecimal;
import java.util.List;

public final class TestData {

    public static final PhotoData JPEG_PHOTO = new PhotoData("image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, 1, 2, 3});

    private TestData() {
    }

    public static FoodEstimate estimate(String dishName, double carbs, double fat, double protein, Ingredient... ingredients) {
        return new FoodEstimate(dishName, List.of(ingredients), macros(carbs, fat, protein));
    }

    public static Macros macros(double carbs, double fat, double protein) {
        return new Macros(BigDecimal.valueOf(carbs), BigDecimal.valueOf(fat), BigDecimal.valueOf(protein));
    }
}
