package fr.epita.babyfoot.itadaki.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReanalysisRequest(
        @Schema(description = "Ce qui était faux dans l'analyse, en langage naturel",
                example = "Ce n'est pas du poulet mais du tofu, et il y a du riz complet")
        @NotBlank
        @Size(max = 1000)
        String hint) {
}
