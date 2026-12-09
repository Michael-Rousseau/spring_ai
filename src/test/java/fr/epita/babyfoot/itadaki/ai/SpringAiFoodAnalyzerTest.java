package fr.epita.babyfoot.itadaki.ai;

import fr.epita.babyfoot.itadaki.application.FoodAnalysisException;
import fr.epita.babyfoot.itadaki.application.PhotoData;
import fr.epita.babyfoot.itadaki.domain.FoodEstimate;
import fr.epita.babyfoot.itadaki.domain.Ingredient;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.util.MimeTypeUtils;

import java.util.List;

import static fr.epita.babyfoot.itadaki.TestData.estimate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SpringAiFoodAnalyzerTest {

    private static final PhotoData PNG_PHOTO = new PhotoData("image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G'});
    private static final String CHICKEN_RICE_JSON = """
            {"dishName": "Poulet riz",
             "ingredients": [{"name": "Poulet", "grams": 150}, {"name": "Riz", "grams": 180}],
             "carbsGrams": 60, "fatGrams": 15.5, "proteinGrams": 35}""";

    @Test
    void turnsTheStructuredAnswerIntoAnEstimate() {
        FoodEstimate estimate = analyzerAnswering(CHICKEN_RICE_JSON).analyze(PNG_PHOTO);

        assertThat(estimate.dishName()).isEqualTo("Poulet riz");
        assertThat(estimate.ingredients()).containsExactly(new Ingredient("Poulet", 150), new Ingredient("Riz", 180));
        assertThat(estimate.macros().fatGrams()).isEqualByComparingTo("15.5");
    }

    @Test
    void sendsThePhotoAndAsksForTheJsonShape() {
        RecordingChatModel model = new RecordingChatModel(CHICKEN_RICE_JSON);

        analyzer(model).analyze(PNG_PHOTO);

        UserMessage message = model.lastPrompt.getUserMessage();
        assertThat(message.getMedia()).hasSize(1);
        assertThat(message.getMedia().getFirst().getMimeType()).isEqualTo(MimeTypeUtils.IMAGE_PNG);
        assertThat(message.getMedia().getFirst().getDataAsByteArray()).isEqualTo(PNG_PHOTO.content());
        assertThat(message.getText()).contains("Analyse cette assiette").contains("carbsGrams");
        assertThat(model.lastPrompt.getSystemMessage().getText()).contains("nutritionniste");
    }

    @Test
    void reanalysisTellsTheModelItsPreviousAnswerAndTheUserHintVerbatim() {
        RecordingChatModel model = new RecordingChatModel(CHICKEN_RICE_JSON);
        FoodEstimate previous = estimate("Poulet riz", 60, 15, 35, new Ingredient("Poulet", 150));

        analyzer(model).reanalyze(PNG_PHOTO, previous, "C'est du {tofu} à 100%");

        String text = model.lastPrompt.getUserMessage().getText();
        assertThat(text).contains("précédente analyse").contains("Poulet riz").contains("Poulet (150 g)");
        assertThat(text).contains("C'est du {tofu} à 100%");
        assertThat(model.lastPrompt.getUserMessage().getMedia()).hasSize(1);
    }

    @Test
    void reportsAnswerThatIsNotJsonAsAnalysisFailure() {
        assertThatThrownBy(() -> analyzerAnswering("Je ne sais pas.").analyze(PNG_PHOTO))
                .isInstanceOf(FoodAnalysisException.class);
    }

    @Test
    void reportsAnswerWithMissingMacrosAsAnalysisFailure() {
        String withoutFat = """
                {"dishName": "Salade", "ingredients": [], "carbsGrams": 5, "proteinGrams": 2}""";

        assertThatThrownBy(() -> analyzerAnswering(withoutFat).analyze(PNG_PHOTO))
                .isInstanceOf(FoodAnalysisException.class)
                .hasMessageContaining("fat");
    }

    @Test
    void reportsModelErrorsAsAnalysisFailure() {
        ChatModel failing = prompt -> {
            throw new IllegalStateException("Connection refused");
        };

        assertThatThrownBy(() -> analyzer(failing).analyze(PNG_PHOTO))
                .isInstanceOf(FoodAnalysisException.class)
                .hasMessageContaining("Connection refused");
    }

    private static SpringAiFoodAnalyzer analyzerAnswering(String reply) {
        return analyzer(new RecordingChatModel(reply));
    }

    private static SpringAiFoodAnalyzer analyzer(ChatModel model) {
        return new SpringAiFoodAnalyzer(ChatClient.builder(model), new PhotoDownscaler());
    }

    private static final class RecordingChatModel implements ChatModel {

        private final String reply;
        private Prompt lastPrompt;

        RecordingChatModel(String reply) {
            this.reply = reply;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            lastPrompt = prompt;
            return new ChatResponse(List.of(new Generation(new AssistantMessage(reply))));
        }
    }
}
