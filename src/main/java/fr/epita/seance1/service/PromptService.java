package fr.epita.seance1.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class PromptService {

    static final String DEFAULT_COMPARE_QUESTION = "Find all the differences between image A and image B.";

    private final ChatClient chatClient;

    public PromptService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder
                .defaultSystem("Format your answers in Markdown.")
                .build();
    }

    public String ask(String prompt) {
        String content = chatClient.prompt()
                .user(prompt)
                .call()
                .content();
        return Objects.requireNonNullElse(content, "");
    }

    public String compareImages(String question, ImageInput imageA, ImageInput imageB) {
        String instruction = question.isBlank() ? DEFAULT_COMPARE_QUESTION : question;
        // The model only sees images in attachment order, so the A/B labels rely on A being attached first.
        String text = """
                Spot-the-difference game (jeu des différences). \
                The first image is A, the second image is B.

                """ + instruction;

        String content = chatClient.prompt()
                .user(user -> user
                        .text(text)
                        .media(imageA.mimeType(), new ByteArrayResource(imageA.content()))
                        .media(imageB.mimeType(), new ByteArrayResource(imageB.content())))
                .call()
                .content();
        return Objects.requireNonNullElse(content, "");
    }
}
