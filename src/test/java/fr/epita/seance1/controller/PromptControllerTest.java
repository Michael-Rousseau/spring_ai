package fr.epita.seance1.controller;

import fr.epita.seance1.converter.MarkdownConverter;
import fr.epita.seance1.service.ImageInput;
import fr.epita.seance1.service.PromptService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.MimeTypeUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PromptController.class)
@Import(MarkdownConverter.class)
class PromptControllerTest {

    private static final MockMultipartFile PNG_A =
            new MockMultipartFile("imageA", "a.png", "image/png", new byte[]{1, 2, 3});
    private static final MockMultipartFile JPEG_B =
            new MockMultipartFile("imageB", "b.jpg", "image/jpeg", new byte[]{4, 5, 6});

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PromptService promptService;

    @Test
    void showsPromptAndCompareForms() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<textarea name=\"prompt\"")))
                .andExpect(content().string(containsString("name=\"imageA\"")))
                .andExpect(content().string(containsString("name=\"imageB\"")))
                .andExpect(content().string(containsString("enctype=\"multipart/form-data\"")));
    }

    @Test
    void rendersModelAnswerAsHtml() throws Exception {
        when(promptService.ask("hello")).thenReturn("Hi **there**");

        mockMvc.perform(post("/").param("prompt", "hello"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>there</strong>")));
    }

    @Test
    void showsErrorWhenModelCallFails() throws Exception {
        when(promptService.ask(anyString())).thenThrow(new IllegalStateException("connection refused"));

        mockMvc.perform(post("/").param("prompt", "hello"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Model call failed: connection refused")));
    }

    @Test
    void rejectsBlankPromptWithoutCallingModel() throws Exception {
        mockMvc.perform(post("/").param("prompt", "   "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prompt is empty.")));

        verify(promptService, never()).ask(anyString());
    }

    @Test
    void comparesBothImagesAndRendersDifferencesAsHtml() throws Exception {
        when(promptService.compareImages(eq("What changed?"), any(), any())).thenReturn("- the **hat** is gone");

        mockMvc.perform(multipart("/compare").file(PNG_A).file(JPEG_B).param("question", "What changed?"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>hat</strong>")))
                .andExpect(content().string(containsString("data:image/png;base64,AQID")))
                .andExpect(content().string(containsString("data:image/jpeg;base64,BAUG")));

        ArgumentCaptor<ImageInput> first = ArgumentCaptor.forClass(ImageInput.class);
        ArgumentCaptor<ImageInput> second = ArgumentCaptor.forClass(ImageInput.class);
        verify(promptService).compareImages(eq("What changed?"), first.capture(), second.capture());
        assertThat(first.getValue().mimeType()).isEqualTo(MimeTypeUtils.IMAGE_PNG);
        assertThat(first.getValue().content()).containsExactly(1, 2, 3);
        assertThat(second.getValue().mimeType()).isEqualTo(MimeTypeUtils.IMAGE_JPEG);
        assertThat(second.getValue().content()).containsExactly(4, 5, 6);
    }

    @Test
    void rejectsCompareWhenAnImageIsMissing() throws Exception {
        mockMvc.perform(multipart("/compare").file(PNG_A))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Select both image A and image B.")));

        verify(promptService, never()).compareImages(any(), any(), any());
    }

    @Test
    void rejectsCompareWhenAFileIsNotPngOrJpeg() throws Exception {
        MockMultipartFile textB = new MockMultipartFile("imageB", "b.txt", "text/plain", "hello".getBytes());

        mockMvc.perform(multipart("/compare").file(PNG_A).file(textB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Only PNG and JPEG images are supported.")));

        verify(promptService, never()).compareImages(any(), any(), any());
    }

    @Test
    void showsErrorWhenImageComparisonFails() throws Exception {
        when(promptService.compareImages(any(), any(), any())).thenThrow(new IllegalStateException("401 bad key"));

        mockMvc.perform(multipart("/compare").file(PNG_A).file(JPEG_B))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Model call failed: 401 bad key")));
    }
}
