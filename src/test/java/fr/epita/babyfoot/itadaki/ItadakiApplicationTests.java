package fr.epita.babyfoot.itadaki;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ItadakiApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void openApiDocumentDescribesEveryEndpoint() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Itadaki API"))
                .andExpect(jsonPath("$.paths['/api/meals'].post").exists())
                .andExpect(jsonPath("$.paths['/api/meals'].get").exists())
                .andExpect(jsonPath("$.paths['/api/meals/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/meals/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/meals/{id}/photo'].get").exists())
                .andExpect(jsonPath("$.paths['/api/meals/{id}/reanalysis'].post").exists())
                .andExpect(jsonPath("$.paths['/api/meals/{id}/corrections'].post").exists())
                .andExpect(jsonPath("$.paths['/api/stats/daily'].get").exists())
                .andExpect(jsonPath("$.paths['/api/stats/summary'].get").exists())
                .andExpect(jsonPath("$.paths['/api/preferences'].get").exists())
                .andExpect(jsonPath("$.paths['/api/preferences'].put").exists());
    }

    @Test
    void servesTheWebPage() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Itadaki")));
    }
}
