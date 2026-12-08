package fr.epita.seance1.controller;

import fr.epita.seance1.converter.MarkdownConverter;
import fr.epita.seance1.service.ImageInput;
import fr.epita.seance1.service.PromptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MimeType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Base64;
import java.util.Set;
import java.util.function.Supplier;

@Controller
public class PromptController {

    private static final Logger log = LoggerFactory.getLogger(PromptController.class);

    private static final Set<String> SUPPORTED_IMAGE_TYPES =
            Set.of(MediaType.IMAGE_PNG_VALUE, MediaType.IMAGE_JPEG_VALUE);

    private final PromptService promptService;
    private final MarkdownConverter markdownConverter;

    public PromptController(PromptService promptService, MarkdownConverter markdownConverter) {
        this.promptService = promptService;
        this.markdownConverter = markdownConverter;
    }

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @PostMapping("/")
    public String submit(@RequestParam String prompt, Model model) {
        model.addAttribute("prompt", prompt);
        if (prompt.isBlank()) {
            model.addAttribute("error", "Prompt is empty.");
            return "index";
        }

        addAnswer(model, () -> promptService.ask(prompt));
        return "index";
    }

    @PostMapping("/compare")
    public String compare(@RequestParam(defaultValue = "") String question,
                          @RequestParam(required = false) MultipartFile imageA,
                          @RequestParam(required = false) MultipartFile imageB,
                          Model model) throws IOException {
        model.addAttribute("question", question);
        if (isMissing(imageA) || isMissing(imageB)) {
            model.addAttribute("error", "Select both image A and image B.");
            return "index";
        }
        if (!isSupportedImage(imageA) || !isSupportedImage(imageB)) {
            model.addAttribute("error", "Only PNG and JPEG images are supported.");
            return "index";
        }

        ImageInput first = toImageInput(imageA);
        ImageInput second = toImageInput(imageB);
        model.addAttribute("imageA", toDataUri(first));
        model.addAttribute("imageB", toDataUri(second));
        addAnswer(model, () -> promptService.compareImages(question, first, second));
        return "index";
    }

    private void addAnswer(Model model, Supplier<String> modelCall) {
        try {
            model.addAttribute("html", markdownConverter.toHtml(modelCall.get()));
        } catch (RuntimeException e) {
            log.error("Model call failed", e);
            model.addAttribute("error", "Model call failed: " + e.getMessage());
        }
    }

    private static boolean isMissing(MultipartFile file) {
        return file == null || file.isEmpty();
    }

    private static boolean isSupportedImage(MultipartFile file) {
        return SUPPORTED_IMAGE_TYPES.contains(file.getContentType());
    }

    private static ImageInput toImageInput(MultipartFile file) throws IOException {
        return new ImageInput(MimeType.valueOf(file.getContentType()), file.getBytes());
    }

    private static String toDataUri(ImageInput image) {
        return "data:" + image.mimeType() + ";base64," + Base64.getEncoder().encodeToString(image.content());
    }
}
