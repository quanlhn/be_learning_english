package com.learningenglish.learning;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** Real TCP/Tomcat cookie + CSRF flow, complementing MockMvc and transactional tests. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LearningHttpIT {
    @LocalServerPort private int port;
    @Autowired private ObjectMapper mapper;
    @Autowired private QuestionVersionRepository questions;
    @Autowired private LearningLessonRepository lessons;
    private HttpClient client;

    @Test
    void browserSessionCanPractiseRetryReadReviewAndThenLoseAccessOnLogout() throws Exception {
        var fixtures = new LearningFixtures(questions, lessons, mapper);
        var q = fixtures.question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice(), "http-" + UUID.randomUUID());
        String topic = "http-" + UUID.randomUUID();
        var lesson = fixtures.lesson(StudyArea.VOCABULARY, EnglishLevel.B2, topic, List.of(q));
        CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        client = HttpClient.newBuilder().cookieHandler(cookies).connectTimeout(Duration.ofSeconds(5)).build();
        assertThat(send("GET", "/api/learning/lessons?area=VOCABULARY", null, null).statusCode()).isEqualTo(401);
        var csrfResponse = send("GET", "/api/auth/csrf", null, null);
        JsonNode csrf = json(csrfResponse);
        assertThat(csrfResponse.headers().firstValue("Set-Cookie").orElse("")).contains("HttpOnly", "SameSite=Lax");
        String previousSession = cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue();
        assertThat(send("POST", "/api/auth/register", Map.of("email", "http-" + UUID.randomUUID() + "@example.com",
                "password", "http-test-password-123"), csrf).statusCode()).isEqualTo(201);
        String authenticatedSession = cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue();
        assertThat(authenticatedSession).isNotEqualTo(previousSession);
        csrf = json(send("GET", "/api/auth/csrf", null, null));
        assertThat(send("PUT", "/api/accounts/me/learning-preferences",
                Map.of("defaultLevel", "B2", "areaLevels", Map.of()), csrf).statusCode()).isEqualTo(200);
        var catalog = send("GET", "/api/learning/lessons?area=VOCABULARY&topic=" + topic, null, null);
        assertThat(catalog.statusCode()).isEqualTo(200);
        assertThat(json(catalog).get("items").size()).isEqualTo(1);
        var started = send("POST", "/api/learning/lessons/" + lesson.getId() + "/attempts",
                Map.of("requestId", UUID.randomUUID()), csrf);
        assertThat(started.statusCode()).isEqualTo(200);
        long id = json(started).get("id").asLong();
        assertThat(started.body()).doesNotContain("correctOptionIds", "acceptedText", "transcript", "rules");
        String submitPath = "/api/learning/attempts/" + id + "/questions/1/submissions";
        var body = Map.of("requestId", UUID.randomUUID(), "answer", Map.of("optionId", "b"));
        var result = send("POST", submitPath, body, csrf);
        var replay = send("POST", submitPath, body, csrf);
        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(json(result).get("correct").asBoolean()).isFalse();
        assertThat(json(replay)).isEqualTo(json(result));
        assertThat(json(send("GET", "/api/review/items", null, null)).get("totalElements").asInt()).isEqualTo(1);
        var summary = send("GET", "/api/learning/attempts/" + id + "/result", null, null);
        assertThat(summary.statusCode()).isEqualTo(200);
        assertThat(json(summary).get("gradedQuestions").asInt()).isEqualTo(1);
        assertThat(send("POST", "/api/auth/logout", Map.of(), csrf).statusCode()).isEqualTo(204);
        assertThat(send("GET", "/api/learning/attempts/" + id, null, null).statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> send(String method, String path, Object body, JsonNode csrf) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(10));
        if (csrf != null) { request.header(csrf.get("headerName").asText(), csrf.get("token").asText()); }
        if (body != null) {
            request.header("Content-Type", "application/json").method(method,
                    HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        } else { request.method(method, HttpRequest.BodyPublishers.noBody()); }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
    private JsonNode json(HttpResponse<String> response) throws Exception { return mapper.readTree(response.body()); }
}
