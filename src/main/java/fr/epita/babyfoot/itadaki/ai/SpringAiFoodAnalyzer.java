package fr.epita.babyfoot.itadaki.ai;

import fr.epita.babyfoot.itadaki.application.FoodAnalysisException;
import fr.epita.babyfoot.itadaki.application.FoodAnalyzer;
import fr.epita.babyfoot.itadaki.application.PhotoData;
import fr.epita.babyfoot.itadaki.domain.FoodEstimate;
import fr.epita.babyfoot.itadaki.domain.Ingredient;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;

import java.util.stream.Collectors;

@Component
public class SpringAiFoodAnalyzer implements FoodAnalyzer {

    static final String SYSTEM_PROMPT = """
            Tu es un nutritionniste. On te montre la photo d'une assiette.
            Identifie le plat et donne-lui un nom en français.
            Liste les ingrédients visibles avec leur poids estimé en grammes.
            Estime les glucides, lipides et protéines du plat entier, en grammes.
            Si la photo ne montre aucun aliment, nomme le plat "Aucun aliment détecté",
            ne liste aucun ingrédient et mets toutes les valeurs à 0.
            """;

    private final ChatClient chatClient;
    private final PhotoDownscaler downscaler;

    public SpringAiFoodAnalyzer(ChatClient.Builder chatClientBuilder, PhotoDownscaler downscaler) {
        this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
        this.downscaler = downscaler;
    }

    @Override
    public FoodEstimate analyze(PhotoData photo) {
        return ask("Analyse cette assiette.", photo);
    }

    @Override
    public FoodEstimate reanalyze(PhotoData photo, FoodEstimate previous, String userHint) {
        String instruction = """
                Ta précédente analyse de cette assiette était incorrecte :
                %s

                Indication de l'utilisateur : %s

                Analyse de nouveau l'assiette en tenant compte de cette indication.
                """.formatted(describe(previous), userHint);
        return ask(instruction, photo);
    }

    private FoodEstimate ask(String instruction, PhotoData photo) {
        PhotoData sent = downscaler.downscale(photo);
        PlateAnalysis analysis;
        try {
            analysis = chatClient.prompt()
                    .user(user -> user
                            .text(instruction)
                            .media(MimeType.valueOf(sent.contentType()), new ByteArrayResource(sent.content())))
                    .call()
                    .entity(PlateAnalysis.class);
        } catch (RuntimeException e) {
            throw new FoodAnalysisException("Le modèle n'a pas pu analyser la photo : " + e.getMessage(), e);
        }

        if (analysis == null) {
            throw new FoodAnalysisException("Le modèle n'a renvoyé aucune analyse.");
        }
        try {
            return analysis.toEstimate();
        } catch (IllegalArgumentException e) {
            throw new FoodAnalysisException("Réponse du modèle incomplète ou invalide : " + e.getMessage(), e);
        }
    }

    private static String describe(FoodEstimate estimate) {
        String ingredients = estimate.ingredients().stream()
                .map(SpringAiFoodAnalyzer::describe)
                .collect(Collectors.joining(", "));
        return "- plat : %s%n- ingrédients : %s%n- glucides : %s g, lipides : %s g, protéines : %s g".formatted(
                estimate.dishName(),
                ingredients.isEmpty() ? "aucun" : ingredients,
                estimate.macros().carbsGrams(),
                estimate.macros().fatGrams(),
                estimate.macros().proteinGrams());
    }

    private static String describe(Ingredient ingredient) {
        return ingredient.name() + " (" + ingredient.grams() + " g)";
    }
}
