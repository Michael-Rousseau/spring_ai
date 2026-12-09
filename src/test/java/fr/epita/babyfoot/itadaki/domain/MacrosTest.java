package fr.epita.babyfoot.itadaki.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static fr.epita.babyfoot.itadaki.TestData.macros;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MacrosTest {

    @Test
    void computesCaloriesWithFourNineFourKilocaloriesPerGram() {
        Macros macros = macros(50, 20, 30);

        assertThat(macros.kilocalories()).isEqualTo(50 * 4 + 20 * 9 + 30 * 4);
    }

    @Test
    void roundsCaloriesToNearestKilocalorie() {
        assertThat(macros(0.1, 0.1, 0).kilocalories()).isEqualTo(1);
    }

    @Test
    void keepsOneDecimalOnGrams() {
        Macros macros = macros(12.345, 0, 7.06);

        assertThat(macros.carbsGrams()).isEqualByComparingTo("12.3");
        assertThat(macros.proteinGrams()).isEqualByComparingTo("7.1");
    }

    @Test
    void rejectsNegativeGrams() {
        assertThatThrownBy(() -> macros(-1, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("carbs");
    }

    @Test
    void rejectsMissingGrams() {
        assertThatThrownBy(() -> new Macros(BigDecimal.ONE, null, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fat");
    }
}
