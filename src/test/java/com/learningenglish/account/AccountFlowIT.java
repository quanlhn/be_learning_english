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
        mvc.perform(put("/api/accounts/me/learning-preferences").header("Authorization", "Bearer " + session.getAttribute("accessToken")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defaultLevel\":\"B2\",\"areaLevels\":{}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.defaultLevel").value("B2"))
                .andExpect(jsonPath("$.levelConfigured").value(true));
        // No Telegram configuration is necessary to complete account setup.
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + session.getAttribute("accessToken")).with(csrf())).andExpect(status().isNoContent());
        MockHttpSession relogged = login(email, null, "TODAY");
        mvc.perform(get("/api/accounts/me").header("Authorization", "Bearer " + relogged.getAttribute("accessToken")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.defaultLevel").value("B2"));
    }

    @Test
    void ac0102ReadingOverridesDefaultAndListeningInheritsIt() throws Exception {
        MockHttpSession session = register(email());
        mvc.perform(put("/api/accounts/me/learning-preferences").header("Authorization", "Bearer " + session.getAttribute("accessToken")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defaultLevel\":\"B2\",\"areaLevels\":{\"READING\":\"C1\"}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.effectiveLevels.READING").value("C1"))
                .andExpect(jsonPath("$.effectiveLevels.LISTENING").value("B2"));
        mvc.perform(get("/api/accounts/me").header("Authorization", "Bearer " + session.getAttribute("accessToken"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.areaLevels.READING").value("C1"))
                .andExpect(jsonPath("$.effectiveLevels.LISTENING").value("B2"));
    }

    @Test
    void avatarIsChosenFromTheBuiltInSetAndPersistsPerAccount() throws Exception {
        MockHttpSession session = register(email());
        String bearer = "Bearer " + session.getAttribute("accessToken");
        mvc.perform(get("/api/accounts/me").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.avatar").value(org.hamcrest.Matchers.nullValue()));
        mvc.perform(put("/api/accounts/me/avatar").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"avatar\":\"OWL\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.avatar").value("OWL"));
        for (String body : new String[] {"{\"avatar\":\"https://example.com/me.png\"}", "{\"avatar\":null}", "{}"}) {
            mvc.perform(put("/api/accounts/me/avatar").header("Authorization", bearer)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/accounts/me").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.avatar").value("OWL"));
        mvc.perform(put("/api/accounts/me/avatar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"avatar\":\"FOX\"}")).andExpect(status().isUnauthorized());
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
            mvc.perform(put("/api/accounts/me/learning-preferences").header("Authorization", "Bearer " + session.getAttribute("accessToken")).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/accounts/me").header("Authorization", "Bearer " + session.getAttribute("accessToken")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.levelConfigured").value(false));
    }

    @Test
    void clearingOverridesAndChangingDefaultPersistForEveryArea() throws Exception {
        MockHttpSession session = register(email());
        mvc.perform(put("/api/accounts/me/learning-preferences").header("Authorization", "Bearer " + session.getAttribute("accessToken")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defaultLevel\":\"B2\",\"areaLevels\":{\"READING\":\"C1\"}}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/accounts/me/learning-preferences").header("Authorization", "Bearer " + session.getAttribute("accessToken")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"C2\",\"areaLevels\":{}}"))
                .andExpect(status().isOk());
        MvcResult result = mvc.perform(get("/api/accounts/me").header("Authorization", "Bearer " + session.getAttribute("accessToken")))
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
        mvc.perform(put("/api/accounts/me/learning-preferences").header("Authorization", "Bearer " + firstSession.getAttribute("accessToken")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"C1\",\"areaLevels\":{}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(first));
        mvc.perform(get("/api/accounts/me").header("Authorization", "Bearer " + secondSession.getAttribute("accessToken"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(second)).andExpect(jsonPath("$.levelConfigured").value(false));
        UUID otherId = accounts.findByEmail(second).orElseThrow().getId();
        mvc.perform(get("/api/accounts/{id}", otherId).header("Authorization", "Bearer " + firstSession.getAttribute("accessToken"))).andExpect(status().isNotFound());
        mvc.perform(put("/api/accounts/{id}/learning-preferences", otherId).header("Authorization", "Bearer " + firstSession.getAttribute("accessToken")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"C2\",\"areaLevels\":{}}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/accounts/me").header("Authorization", "Bearer " + secondSession.getAttribute("accessToken")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.levelConfigured").value(false));
        mvc.perform(get("/api/accounts/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void registerAndLoginIssueTokensValidForThirtyDays() throws Exception {
        String email=email();
        for(String endpoint:java.util.List.of("register","login")) {
            var result=mvc.perform(post("/api/auth/"+endpoint).contentType(MediaType.APPLICATION_JSON).content(credentials(email)))
                    .andExpect(status().is(endpoint.equals("register")?201:200)).andReturn();
            var body=mapper.readTree(result.getResponse().getContentAsString());
            String raw=body.path("accessToken").asText();
            var claims=mapper.readTree(java.util.Base64.getUrlDecoder().decode(raw.split("\\.")[1]));
            long lifetime=java.time.Duration.ofDays(30).toSeconds();
            assertThat(body.path("expiresIn").asLong()).isEqualTo(lifetime);
            assertThat(claims.path("exp").asLong()-claims.path("iat").asLong()).isEqualTo(lifetime);
            var expires=java.time.Instant.parse(body.path("expiresAt").asText());
            assertThat(expires.getEpochSecond()).isEqualTo(claims.path("exp").asLong());
            assertThat(jdbc.queryForObject("SELECT expires_at FROM account_access_token WHERE token_hash=?",
                    java.sql.Timestamp.class,com.learningenglish.account.security.AccessTokenService.hash(raw)).toInstant()).isEqualTo(expires);
            mvc.perform(get("/api/accounts/me").header("Authorization","Bearer "+raw)).andExpect(status().isOk());
        }
    }

    @Test
    void tokenIsHashedNoSessionAndCookieDoesNotAuthenticate() throws Exception {
        var result=mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials(email())))
                .andExpect(status().isCreated()).andReturn();
        String raw=mapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
        assertThat(raw.split("\\.")).hasSize(3);
        var claims=mapper.readTree(java.util.Base64.getUrlDecoder().decode(raw.split("\\.")[1]));
        var body=mapper.readTree(result.getResponse().getContentAsString());
        assertThat(claims.path("sub").asText()).isEqualTo(body.path("account").path("id").asText());
        assertThat(claims.path("email").asText()).isEqualTo(body.path("account").path("email").asText());
        assertThat(claims.path("roles").get(0).asText()).isEqualTo("LEARNER");
        assertThat(claims.path("exp").asLong()).isEqualTo(java.time.Instant.parse(body.path("expiresAt").asText()).getEpochSecond());
        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM account_access_token WHERE token_hash=?",Integer.class,raw)).isZero();
        mvc.perform(get("/api/accounts/me").header("Authorization","Bearer "+raw)).andExpect(status().isOk());
        String[] parts=raw.split("\\.");
        String forged=parts[0]+"."+java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("{\"roles\":[\"ADMIN\"]}".getBytes(java.nio.charset.StandardCharsets.UTF_8))+"."+parts[2];
        mvc.perform(get("/api/accounts/me").header("Authorization","Bearer "+forged)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/accounts/me").cookie(new jakarta.servlet.http.Cookie("JSESSIONID",raw))).andExpect(status().isUnauthorized());
    }
    @Test
    void expiredRevokedMalformedAndMissingTokensAreRejected() throws Exception {
        var session=register(email());String raw=(String)session.getAttribute("accessToken");
        mvc.perform(get("/api/accounts/me").header("Authorization","Bearer invalid")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout").header("Authorization","Bearer "+raw)).andExpect(status().isNoContent());
        mvc.perform(get("/api/accounts/me").header("Authorization","Bearer "+raw)).andExpect(status().isUnauthorized());
        var fresh=register(email());String expired=(String)fresh.getAttribute("accessToken");
        jdbc.update("UPDATE account_access_token SET issued_at=CURRENT_TIMESTAMP - INTERVAL '2' HOUR, expires_at=CURRENT_TIMESTAMP - INTERVAL '1' HOUR WHERE token_hash=?",com.learningenglish.account.security.AccessTokenService.hash(expired));
        mvc.perform(get("/api/accounts/me").header("Authorization","Bearer "+expired)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout")).andExpect(status().isUnauthorized());
    }
    @Autowired private com.learningenglish.account.security.JwtAccessTokenCodec jwt;
    @Test void signedJwtStillRequiresRegisteredTokenAndMatchingOwner() throws Exception {
        var holder=register(email());String raw=(String)holder.getAttribute("accessToken");
        var claims=mapper.readTree(java.util.Base64.getUrlDecoder().decode(raw.split("\\.")[1]));
        var now=java.time.Instant.now();
        var profile=new AccountResponse(UUID.fromString(claims.path("sub").asText()),claims.path("email").asText(),null,Map.of(),Map.of(),false);
        String unregistered=jwt.issue(profile,now,now.plusSeconds(3600));
        mvc.perform(get("/api/accounts/me").header("Authorization","Bearer "+unregistered)).andExpect(status().isUnauthorized());
        var other=register(email());String otherRaw=(String)other.getAttribute("accessToken");
        var otherClaims=mapper.readTree(java.util.Base64.getUrlDecoder().decode(otherRaw.split("\\.")[1]));
        jdbc.update("UPDATE account_access_token SET account_id=? WHERE token_hash=?",UUID.fromString(otherClaims.path("sub").asText()),com.learningenglish.account.security.AccessTokenService.hash(raw));
        mvc.perform(get("/api/accounts/me").header("Authorization","Bearer "+raw)).andExpect(status().isUnauthorized());
    }
    @Test
    void separateLoginTokensAreIndependentAndWorkWithoutCsrf() throws Exception {
        String email=email();var first=register(email);var second=login(email,null,"SELECT_LEVEL");
        assertThat(first.getAttribute("accessToken")).isNotEqualTo(second.getAttribute("accessToken"));
        mvc.perform(post("/api/auth/logout").header("Authorization","Bearer "+first.getAttribute("accessToken"))).andExpect(status().isNoContent());
        mvc.perform(put("/api/accounts/me/learning-preferences").header("Authorization","Bearer "+second.getAttribute("accessToken"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"defaultLevel\":\"B2\",\"areaLevels\":{}}" )).andExpect(status().isOk());
    }

    @Test void expiredClientHeaderDoesNotPreventCredentialLoginAndTokenIsNeverSetAsCookie() throws Exception {
        String email=email();register(email);
        mvc.perform(post("/api/auth/login").header("Authorization","Bearer expired-client-token")
                .contentType(MediaType.APPLICATION_JSON).content(credentials(email)))
                .andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.accessToken").isString()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist());
    }

    @Test void legacyAuthenticatedSessionAndQueryTokenDoNotAuthorizeRequests() throws Exception {
        var token=register(email());String raw=(String)token.getAttribute("accessToken");
        var oldSession=new MockHttpSession();
        oldSession.setAttribute("SPRING_SECURITY_CONTEXT",new org.springframework.security.core.context.SecurityContextImpl(
                org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated("legacy-owner",null,
                    java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_LEARNER")))));
        mvc.perform(get("/api/accounts/me").session(oldSession)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/accounts/me").param("access_token",raw)).andExpect(status().isUnauthorized());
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
        mvc.perform(get("/api/accounts/learning-options").header("Authorization", "Bearer " + session.getAttribute("accessToken"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.learningLevels.length()").value(4))
                .andExpect(jsonPath("$.studyAreas.length()").value(5));
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
        assertThat(flyway.info().current().getVersion().toString()).isEqualTo("16");
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/logout'].post.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/accounts/me/learning-preferences'].put").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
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
        MockHttpSession holder=new MockHttpSession(); holder.setAttribute("accessToken",mapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText()); return holder;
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
        MockHttpSession holder=new MockHttpSession(); holder.setAttribute("accessToken",mapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText()); return holder;
    }

    private String credentials(String email) throws Exception {
        return mapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
    }

    private String email() {
        return "learner-" + UUID.randomUUID() + "@example.com";
    }
}
