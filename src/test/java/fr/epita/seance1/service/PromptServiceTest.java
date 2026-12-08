package fr.epita.seance1.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.util.MimeTypeUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PromptServiceTest {

    private static final ImageInput IMAGE_A = new ImageInput(MimeTypeUtils.IMAGE_PNG, new byte[]{1, 2, 3});
    private static final ImageInput IMAGE_B = new ImageInput(MimeTypeUtils.IMAGE_JPEG, new byte[]{4, 5, 6});

    private final RecordingChatModel chatModel = new RecordingChatModel("- one difference");
    private final PromptService service = new PromptService(ChatClient.builder(chatModel));

    @Test
    void attachesImageAThenImageBToTheUserMessage() {
        String answer = service.compareImages("What changed?", IMAGE_A, IMAGE_B);

        assertThat(answer).isEqualTo("- one difference");
        List<Media> media = chatModel.lastUserMessage().getMedia();
        assertThat(media).hasSize(2);
        assertThat(media.get(0).getMimeType()).isEqualTo(MimeTypeUtils.IMAGE_PNG);
        assertThat(media.get(0).getDataAsByteArray()).containsExactly(1, 2, 3);
        assertThat(media.get(1).getMimeType()).isEqualTo(MimeTypeUtils.IMAGE_JPEG);
        assertThat(media.get(1).getDataAsByteArray()).containsExactly(4, 5, 6);
        assertThat(chatModel.lastUserMessage().getText())
                .contains("first image is A, the second image is B")
                .endsWith("What changed?");
    }

    @Test
    void asksForAllDifferencesWhenQuestionIsBlank() {
        service.compareImages("  ", IMAGE_A, IMAGE_B);

        assertThat(chatModel.lastUserMessage().getText()).endsWith(PromptService.DEFAULT_COMPARE_QUESTION);
    }

    @Test
    void keepsCurlyBracesInQuestionVerbatim() {
        service.compareImages("Is {the cat} in both?", IMAGE_A, IMAGE_B);

        assertThat(chatModel.lastUserMessage().getText()).endsWith("Is {the cat} in both?");
    }

    private static final class RecordingChatModel implements ChatModel {

        private final String reply;
        private Prompt lastPrompt;

        RecordingChatModel(String reply) {
            this.reply = reply;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            this.lastPrompt = prompt;
            return new ChatResponse(List.of(new Generation(new AssistantMessage(reply))));
        }

        UserMessage lastUserMessage() {
            return lastPrompt.getUserMessage();
        }
    }
}
