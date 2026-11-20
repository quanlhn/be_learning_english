package com.learningenglish.account;

import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountFlowIT {

    private static final String PASSWORD = "test-password-123";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Flyway flyway;

    @Autowired
    private AccountService accountService;

    @Autowired
    private PlatformTransactionManager transactions;

    @Test
    void ac0101RegisterSelectB2SkipTelegramAndLoginReturnsToday() throws Exception {
        String email = email();
        MockHttpSession session = register(email);
        mvc.perform(put("/api/accounts/me/learning-preferences").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defaultLevel\":\"B2\",\"areaLevels\":{}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.defaultLevel").value("B2"))
                .andExpect(jsonPath("$.levelConfigured").value(true));
        // No Telegram configuration is necessary to complete account setup.
        mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());
        MockHttpSession relogged = login(email, null, "TODAY");
        mvc.perform(get("/api/accounts/me").session(relogged))
                .andExpect(status().isOk()).andExpect(jsonPath("$.defaultLevel").value("B2"));
    }

    @Test
    void ac0102ReadingOverridesDefaultAndListeningInheritsIt() throws Exception {
        MockHttpSession session = register(email());
        mvc.perform(put("/api/accounts/me/learning-preferences").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defaultLevel\":\"B2\",\"areaLevels\":{\"READING\":\"C1\"}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.effectiveLevels.READING").value("C1"))
                .andExpect(jsonPath("$.effectiveLevels.LISTENING").value("B2"));
        mvc.perform(get("/api/accounts/me").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.areaLevels.READING").value("C1"))
                .andExpect(jsonPath("$.effectiveLevels.LISTENING").value("B2"));
    }

    @Test
    void normalizationDuplicateAndHashAreEnforced() throws Exception {
        String email = email();
        register("  " + email.toUpperCase(java.util.Locale.ROOT) + "  ");
        Account stored = accounts.findByEmail(email).orElseThrow();
        assertThat(stored.getPasswordHash()).isNotEqualTo(PASSWORD).startsWith("{pbkdf2@SpringSecurity_v5_8}");
        assertThat(encoder.matches(PASSWORD, stored.getPasswordHash())).isTrue();

        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(email)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"))
                .andExpect(jsonPath("$.errors[0].field").value("email"));
        assertThatThrownBy(() -> jdbc.update("INSERT INTO learner_account (id,email,password_hash,created_at,version) "
                        + "VALUES (?,?,?,CURRENT_TIMESTAMP,0)", UUID.randomUUID(), email, "test-hash"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void incompleteAccountAlwaysReturnsToLevelSelection() throws Exception {
        String email = email();
        register(email);
        login(email, NavigationTarget.PROFILE, "SELECT_LEVEL");
    }

    @Test
    void invalidCredentialsAreGenericForWrongPasswordAndUnknownEmail() throws Exception {
        String known = email();
        register(known);
        for (String email : new String[] {known, email()}) {
            mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of("email", email, "password", "wrong-password"))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value(
                            "Email or password is incorrect, or the account is no longer available."))
                    .andExpect(jsonPath("$.password").doesNotExist());
        }
    }

    @Test
    void invalidRegistrationIsAFieldErrorWithoutRejectedValues() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"invalid-email\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors").isArray())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain("short", "invalid-email", "rejectedValue"));
    }

    @Test
    void invalidLevelsNullOverridesAndAreasAreRejectedWithoutPartialWrite() throws Exception {
        MockHttpSession session = register(email());
        for (String body : new String[] {
                "{\"defaultLevel\":\"A1\",\"areaLevels\":{}}",
                "{\"defaultLevel\":null,\"areaLevels\":{}}",
                "{\"defaultLevel\":\"B2\",\"areaLevels\":null}",
                "{\"defaultLevel\":\"B2\",\"areaLevels\":{\"WRITING\":\"C1\"}}",
                "{\"defaultLevel\":\"B2\",\"areaLevels\":{\"READING\":null}}"}) {
            mvc.perform(put("/api/accounts/me/learning-preferences").session(session).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/accounts/me").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.levelConfigured").value(false));
    }

    @Test
    void clearingOverridesAndChangingDefaultPersistForEveryArea() throws Exception {
        MockHttpSession session = register(email());
        mvc.perform(put("/api/accounts/me/learning-preferences").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defaultLevel\":\"B2\",\"areaLevels\":{\"READING\":\"C1\"}}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/accounts/me/learning-preferences").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"C2\",\"areaLevels\":{}}"))
                .andExpect(status().isOk());
        MvcResult result = mvc.perform(get("/api/accounts/me").session(session))
                .andExpect(status().isOk()).andReturn();
        JsonNode profile = mapper.readTree(result.getResponse().getContentAsString());
        assertThat(profile.get("areaLevels").size()).isZero();
        assertThat(profile.get("effectiveLevels").size()).isEqualTo(5);
        profile.get("effectiveLevels").elements().forEachRemaining(level -> assertThat(level.asText()).isEqualTo("C2"));
    }

    @Test
    void profilesAndChangesAreOwnedByTheAuthenticatedAccount() throws Exception {
        String first = email();
        MockHttpSession firstSession = register(first);
        String second = email();
        MockHttpSession secondSession = register(second);
        mvc.perform(put("/api/accounts/me/learning-preferences").session(firstSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"C1\",\"areaLevels\":{}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(first));
        mvc.perform(get("/api/accounts/me").session(secondSession)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(second)).andExpect(jsonPath("$.levelConfigured").value(false));
        UUID otherId = accounts.findByEmail(second).orElseThrow().getId();
        mvc.perform(get("/api/accounts/{id}", otherId).session(firstSession)).andExpect(status().isNotFound());
        mvc.perform(put("/api/accounts/{id}/learning-preferences", otherId).session(firstSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"C2\",\"areaLevels\":{}}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/accounts/me").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.levelConfigured").value(false));
        mvc.perform(get("/api/accounts/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void realCsrfHandshakeRotatesSessionAndRejectsOldTokenAfterRegistration() throws Exception {
        MvcResult before = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) before.getRequest().getSession(false);
        String originalSessionId = session.getId();
        JsonNode csrf = mapper.readTree(before.getResponse().getContentAsString());
        String headerName = csrf.get("headerName").asText();
        String token = csrf.get("token").asText();
        String email = email();
        mvc.perform(post("/api/auth/register").session(session).header(headerName, token)
                        .contentType(MediaType.APPLICATION_JSON).content(credentials(email)))
                .andExpect(status().isCreated());
        assertThat(session.getId()).isNotEqualTo(originalSessionId);
        org.springframework.security.core.context.SecurityContext context =
                (org.springframework.security.core.context.SecurityContext) session.getAttribute("SPRING_SECURITY_CONTEXT");
        assertThat(context.getAuthentication().getCredentials()).isNull();
        assertThat(((org.springframework.security.core.userdetails.UserDetails) context.getAuthentication().getPrincipal())
                .getPassword()).isNull();
        mvc.perform(put("/api/accounts/me/learning-preferences").session(session).header(headerName, token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"B2\",\"areaLevels\":{}}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        MvcResult after = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        String refreshed = mapper.readTree(after.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(put("/api/accounts/me/learning-preferences").session(session).header(headerName, refreshed)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"B2\",\"areaLevels\":{}}"))
                .andExpect(status().isOk());
    }

    @Test
    void csrfProtectsRegistrationLoginUpdatesAndLogout() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials(email())))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials(email())))
                .andExpect(status().isForbidden());
        MockHttpSession session = register(email());
        mvc.perform(put("/api/accounts/me/learning-preferences").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"B2\",\"areaLevels\":{}}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void logoutInvalidatesSessionAndExpiredSessionCanReturnToProfileAfterLogin() throws Exception {
        String email = email();
        MockHttpSession session = register(email);
        mvc.perform(put("/api/accounts/me/learning-preferences").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"B1\",\"areaLevels\":{}}"))
                .andExpect(status().isOk());
        String oldSessionId = session.getId();
        mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent()).andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("JSESSIONID=")));
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/api/accounts/me").cookie(new jakarta.servlet.http.Cookie("JSESSIONID", oldSessionId)))
                .andExpect(status().isUnauthorized());
        login(email, NavigationTarget.PROFILE, "PROFILE");
    }

    @Test
    void arbitraryRedirectTargetIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\",\"password\":\"password123\",\"returnTo\":\"https://attacker.invalid\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void optionsMigrationAndOpenApiExposeOnlyTheSupportedContract() throws Exception {
        MockHttpSession session = register(email());
        mvc.perform(get("/api/accounts/learning-options").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.learningLevels.length()").value(4))
                .andExpect(jsonPath("$.studyAreas.length()").value(5));
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
        assertThat(flyway.info().current().getVersion().toString()).isEqualTo("6");
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/logout'].post.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/accounts/me/learning-preferences'].put").exists())
                .andExpect(jsonPath("$.components.securitySchemes.session.in").value("cookie"));
    }

    @Test
    void staleConcurrentWriteCannotOverwriteCommittedPreferences() throws Exception {
        String email = email();
        register(email);
        UUID id = accounts.findByEmail(email).orElseThrow().getId();
        Account stale = new TransactionTemplate(transactions).execute(status -> {
            Account loaded = accounts.findById(id).orElseThrow();
            loaded.getAreaLevels();
            return loaded;
        });
        accountService.replaceLearningPreferences(id,
                new LearningPreferencesRequest(EnglishLevel.B2, Map.of(StudyArea.READING, EnglishLevel.C1)));
        stale.replaceLearningPreferences(EnglishLevel.C2, Map.of());
        assertThatThrownBy(() -> accounts.saveAndFlush(stale))
                .isInstanceOf(org.springframework.orm.ObjectOptimisticLockingFailureException.class);
        assertThat(accountService.getProfile(id).effectiveLevels()).containsEntry(StudyArea.READING, EnglishLevel.C1)
                .containsEntry(StudyArea.LISTENING, EnglishLevel.B2);
    }

    @Test
    void longUnicodePasswordIsNotTrimmedOrTruncated() throws Exception {
        String email = email();
        String password = "  " + "漢".repeat(30) + "one  ";
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", password.strip()))))
                .andExpect(status().isUnauthorized());
    }

    private MockHttpSession register(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(credentials(email)))
                .andExpect(status().isCreated()).andExpect(header().string("Location", "/api/accounts/me"))
                .andExpect(jsonPath("$.nextStep").value("SELECT_LEVEL"))
                .andExpect(jsonPath("$.account.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.account.password").doesNotExist()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private MockHttpSession login(String email, NavigationTarget returnTo, String expected) throws Exception {
        Map<String, String> body = new java.util.HashMap<>();
        body.put("email", email);
        body.put("password", PASSWORD);
        if (returnTo != null) {
            body.put("returnTo", returnTo.name());
        }
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nextStep").value(expected)).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String credentials(String email) throws Exception {
        return mapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
    }

    private String email() {
        return "learner-" + UUID.randomUUID() + "@example.com";
    }
}
