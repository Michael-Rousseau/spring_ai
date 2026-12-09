package fr.epita.babyfoot.itadaki;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs on a real Tomcat: without one, Boot does not apply the server.servlet.session.cookie settings,
 * and the only link between the two requests is the SESSION cookie, as in a browser.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SessionStorageTest {

    private static final Pattern SESSION_COOKIE = Pattern.compile("SESSION=([^;]+)");
    private static final int THIRTY_DAYS_IN_SECONDS = 30 * 24 * 60 * 60;

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void preferencesAreStoredInTheSessionTablesAndReadBackThroughTheCookie() throws Exception {
        HttpResponse<String> saved = send(HttpRequest.newBuilder(uri("/api/preferences"))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString("{\"dailyKilocalorieGoal\": 2100}")));

        assertThat(saved.statusCode()).isEqualTo(200);
        String setCookie = saved.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(setCookie).contains("HttpOnly", "SameSite=Lax", "Max-Age=" + THIRTY_DAYS_IN_SECONDS);
        Integer storedAttributes = jdbc.queryForObject(
                "select count(*) from SPRING_SESSION_ATTRIBUTES where ATTRIBUTE_NAME = 'preferences'", Integer.class);
        assertThat(storedAttributes).isPositive();

        Matcher sessionId = SESSION_COOKIE.matcher(setCookie);
        assertThat(sessionId.find()).isTrue();
        HttpResponse<String> read = send(HttpRequest.newBuilder(uri("/api/preferences"))
                .header("Cookie", "SESSION=" + sessionId.group(1)));

        assertThat(read.body()).contains("\"dailyKilocalorieGoal\":2100");
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
