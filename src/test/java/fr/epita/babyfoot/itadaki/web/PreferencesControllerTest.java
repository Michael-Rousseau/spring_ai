package fr.epita.babyfoot.itadaki.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PreferencesController.class)
class PreferencesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void readingPreferencesWithoutSessionReturnsNoGoalAndCreatesNoSession() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/preferences"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyKilocalorieGoal").doesNotExist())
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void savedGoalIsKeptInTheSession() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(put("/api/preferences").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"dailyKilocalorieGoal\": 1800}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyKilocalorieGoal").value(1800));

        assertThat(session.getAttribute(PreferencesController.SESSION_ATTRIBUTE)).isEqualTo(new Preferences(1800));
        mockMvc.perform(get("/api/preferences").session(session))
                .andExpect(jsonPath("$.dailyKilocalorieGoal").value(1800));
    }

    @Test
    void nullGoalRemovesTheGoal() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PreferencesController.SESSION_ATTRIBUTE, new Preferences(1800));

        mockMvc.perform(put("/api/preferences").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"dailyKilocalorieGoal\": null}"))
                .andExpect(status().isOk());

        assertThat(session.getAttribute(PreferencesController.SESSION_ATTRIBUTE)).isEqualTo(Preferences.NONE);
    }

    @Test
    void rejectsUnrealisticGoals() throws Exception {
        for (int goal : new int[]{100, 20000}) {
            mockMvc.perform(put("/api/preferences")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"dailyKilocalorieGoal\": " + goal + "}"))
                    .andExpect(status().isBadRequest());
        }
    }
}
