package com.syskan.lms.identity.api;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.syskan.lms.identity.domain.User;
import com.syskan.lms.identity.security.JwtProperties;
import com.syskan.lms.identity.security.RsaKeys;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.syskan.lms.identity.support.MySqlTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// The whole flow through real HTTP handling, the real security filter chain, bcrypt and MySQL:
// register, login, use the token on /users/me, JWKS, lockout and the error bodies.
@SpringBootTest
class AuthApiTest extends MySqlTestBase {

    private static final String PASSWORD = "s3cret-pass";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private RsaKeys rsaKeys;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        cleanTables();
    }

    // These requests really commit, and every test class shares one MySQL container, so empty
    // the tables before AND after each test. Otherwise the next class finds ana@example.com.
    @AfterEach
    void cleanTables() {
        jdbc.update("DELETE FROM user_roles");
        jdbc.update("DELETE FROM users");
    }

    @Test
    void registerCreatesAnActiveLearnerAndNeverShowsThePassword() throws Exception {
        register("Ana@Example.com")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.roles[0]").value("LEARNER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void sameEmailCannotRegisterTwice() throws Exception {
        register("ana@example.com").andExpect(status().isCreated());

        register("ANA@example.com")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void invalidRegistrationHasFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"short\",\"firstName\":\"\",\"lastName\":\"Lima\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(3))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/register"));
    }

    @Test
    void malformedJsonIs400() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void loginReturnsATokenThatOpensUsersMe() throws Exception {
        register("ana@example.com");

        String body = login("ana@example.com", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.email").value("ana@example.com"))
                .andExpect(jsonPath("$.user.firstName").value("Ana"))
                .andExpect(jsonPath("$.user.roles[0]").value("LEARNER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.roles[0]").value("LEARNER"));
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        register("ana@example.com");

        login("ana@example.com", "wrong-pass")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        login("nobody@example.com", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void fiveWrongPasswordsLockTheAccountEvenForTheRightPassword() throws Exception {
        register("ana@example.com");
        for (int i = 1; i < User.MAX_FAILED_LOGINS; i++) {
            login("ana@example.com", "wrong-pass").andExpect(status().isUnauthorized());
        }

        login("ana@example.com", "wrong-pass")
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
        login("ana@example.com", PASSWORD)
                .andExpect(status().isLocked());
    }

    @Test
    void deactivatedAccountCannotLogIn() throws Exception {
        register("ana@example.com");
        jdbc.update("UPDATE users SET status = 'INACTIVE' WHERE email = 'ana@example.com'");

        login("ana@example.com", PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));
    }

    @Test
    void missingGarbageAndExpiredTokensGetThe401ApiErrorBody() throws Exception {
        expectUnauthorizedBody(mvc.perform(get("/api/v1/users/me")));
        expectUnauthorizedBody(mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer not.a.token")));
        expectUnauthorizedBody(mvc.perform(get("/api/v1/users/me")
                .header("Authorization", "Bearer " + expiredToken())));
    }

    @Test
    void passwordOver72BytesIsRejected() throws Exception {
        // 37 x é = 37 characters (passes @Size) but 74 bytes (bcrypt would cut it).
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).characterEncoding("UTF-8")
                        .content("{\"email\":\"ana@example.com\",\"password\":\"%s\",\"firstName\":\"Ana\",\"lastName\":\"Lima\"}"
                                .formatted("é".repeat(37))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("passwordWithinBcryptLimit"));
    }

    private static void expectUnauthorizedBody(org.springframework.test.web.servlet.ResultActions result)
            throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/v1/users/me"))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    // Signed with our real key, right issuer and audience, but it ran out an hour ago.
    private String expiredToken() {
        Instant past = Instant.now().minus(Duration.ofHours(2));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .audience(List.of(jwtProperties.audience()))
                .subject(UUID.randomUUID().toString())
                .issuedAt(past)
                .expiresAt(past.plus(Duration.ofMinutes(15)))
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(rsaKeys.keyId()).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    @Test
    void tokenOfADeletedUserFindsNoProfile() throws Exception {
        register("ana@example.com");
        String token = JsonPath.read(login("ana@example.com", PASSWORD).andReturn().getResponse().getContentAsString(),
                "$.accessToken");
        jdbc.update("DELETE FROM user_roles");
        jdbc.update("DELETE FROM users");

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void jwksIsPublicAndHoldsOnlyThePublicKey() throws Exception {
        mvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].alg").value("RS256"))
                .andExpect(jsonPath("$.keys[0].kid").isNotEmpty())
                .andExpect(jsonPath("$.keys[0].n").isNotEmpty())
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions register(String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\",\"firstName\":\"Ana\",\"lastName\":\"Lima\"}"
                        .formatted(email, PASSWORD)));
    }

    private org.springframework.test.web.servlet.ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }
}
