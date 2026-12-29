package com.syskan.lms.gateway;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

// The real gateway on a random port in front of seven tiny fake services (JDK HttpServer, no
// extra libraries). The fake identity-service also serves a JWKS with a test key, so tokens are
// checked exactly like in Docker. Each fake answers with its name and the headers it received.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutingTest {

    private static final String ISSUER = "lms-identity-service";
    private static final String AUDIENCE = "lms-api";
    private static final RSAKey KEY = newKey();
    private static final Map<String, HttpServer> SERVICES = new LinkedHashMap<>();

    static {
        for (String name : List.of("identity", "course", "content", "enrollment-assessment", "review",
                "notification-reporting", "assistant")) {
            SERVICES.put(name, fakeService(name));
        }
    }

    @DynamicPropertySource
    static void serviceUrls(DynamicPropertyRegistry registry) {
        SERVICES.forEach((name, server) ->
                registry.add("services." + name, () -> "http://127.0.0.1:" + server.getAddress().getPort()));
    }

    @Value("${local.server.port}")
    private int port;

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port)
                .responseTimeout(Duration.ofSeconds(20)).build();
    }

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
            "GET,    /api/v1/users/me,                                identity",
            "GET,    /api/v1/admin/users,                             identity",
            "GET,    /api/v1/courses,                                 course",
            "PUT,    /api/v1/courses/c1,                              course",
            "PATCH,  /api/v1/courses/c1/publish,                      course",
            "GET,    /api/v1/courses/manage,                          course",
            "GET,    /api/v1/categories,                              course",
            "POST,   /api/v1/categories,                              course",
            "PUT,    /api/v1/categories/k1,                           course",
            "GET,    /api/v1/courses/c1/content,                      content",
            "POST,   /api/v1/courses/c1/modules,                      content",
            "PUT,    /api/v1/courses/c1/modules/reorder,              content",
            "PUT,    /api/v1/modules/m1,                              content",
            "POST,   /api/v1/lessons/l1/resources,                    content",
            "GET,    /api/v1/learners/u1/courses/c1/progress,         content",
            "GET,    /api/v1/courses/c1/assessments,                  enrollment-assessment",
            "GET,    /api/v1/courses/c1/learner-assessments,          enrollment-assessment",
            "POST,   /api/v1/assessments/a1/attempts,                 enrollment-assessment",
            "GET,    /api/v1/attempts,                                enrollment-assessment",
            "PUT,    /api/v1/questions/q1,                            enrollment-assessment",
            "GET,    /api/v1/learner-assessments/x1,                  enrollment-assessment",
            "POST,   /api/v1/courses/c1/enrollments,                  enrollment-assessment",
            "GET,    /api/v1/enrollments,                             enrollment-assessment",
            "GET,    /api/v1/enrollments/e1,                          enrollment-assessment",
            "GET,    /api/v1/courses/c1/rating,                       review",
            "GET,    /api/v1/courses/c1/reviews,                      review",
            "POST,   /api/v1/enrollments/e1/reviews,                  review",
            "GET,    /api/v1/enrollments/e1/review,                   review",
            "PATCH,  /api/v1/admin/reviews/r1/moderation,             review",
            "GET,    /api/v1/notifications,                           notification-reporting",
            "GET,    /api/v1/admin/reports/summary,                   notification-reporting",
            "POST,   /api/v1/ask,                                     assistant",
            "POST,   /api/v1/documents,                               assistant",
            "GET,    /api/v1/documents/d1,                            assistant",
            "POST,   /api/v1/reindex,                                 assistant"
    })
    void eachPathGoesToItsService(String method, String path, String service) {
        client.method(HttpMethod.valueOf(method)).uri(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(AUDIENCE, ISSUER, Instant.now()))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).value(body -> assertLine(body, "service=" + service));
    }

    @Test
    void validTokenIsForwardedWithUserHeadersAndFakeHeadersAreReplaced() {
        client.get().uri("/api/v1/courses")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(AUDIENCE, ISSUER, Instant.now()))
                .header("X-User-Id", "00000000-0000-0000-0000-000000000001")
                .header("X-User-Roles", "ADMIN")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).value(body -> {
                    assertLine(body, "user=11111111-1111-1111-1111-111111111111");
                    assertLine(body, "roles=LEARNER,TRAINER");
                    assertLine(body, "auth=true");
                });
    }

    @Test
    void requestWithoutATokenIsRejected() {
        client.get().uri("/api/v1/courses").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void garbageWrongAudienceWrongIssuerAndExpiredTokensAreRejected() {
        List.of("not.a.jwt",
                token("another-api", ISSUER, Instant.now()),
                token(AUDIENCE, "someone-else", Instant.now()),
                token(AUDIENCE, ISSUER, Instant.now().minus(Duration.ofHours(1))))
                .forEach(bad -> client.get().uri("/api/v1/courses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bad)
                        .exchange()
                        .expectStatus().isUnauthorized());
    }

    @Test
    void registerAndLoginArePublicButStillCannotFakeAUser() {
        client.post().uri("/api/v1/auth/login")
                .header("X-User-Id", "00000000-0000-0000-0000-000000000001")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).value(body -> {
                    assertLine(body, "service=identity");
                    assertLine(body, "user=none");
                });
        client.post().uri("/api/v1/auth/register").exchange().expectStatus().isOk();
    }

    @Test
    void unknownPathIs404ForALoggedInUser() {
        client.get().uri("/api/v1/nothing-here")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(AUDIENCE, ISSUER, Instant.now()))
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void assistantNeedsAToken() {
        List.of("/api/v1/ask", "/api/v1/documents", "/api/v1/reindex")
                .forEach(path -> client.post().uri(path).exchange().expectStatus().isUnauthorized());
    }

    @Test
    void publicKeysAreReadableWithoutATokenButNothingElseIs() {
        client.get().uri("/.well-known/jwks.json").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.keys[0].kid").isEqualTo("test-kid")
                .jsonPath("$.keys[0].d").doesNotExist(); // the private part
        client.post().uri("/.well-known/jwks.json").exchange().expectStatus().isUnauthorized();
        client.get().uri("/.well-known/other").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void healthIsPublic() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    @Test
    void corsPreflightIsAllowedOnlyForTheFrontend() {
        client.options().uri("/api/v1/courses")
                .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173");
        client.options().uri("/api/v1/courses")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isForbidden();
    }

    // ----- helpers -----

    private static void assertLine(String body, String line) {
        org.assertj.core.api.Assertions.assertThat(body.lines()).contains(line);
    }

    private static String token(String audience, String issuer, Instant issuedAt) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .audience(audience)
                .subject("11111111-1111-1111-1111-111111111111")
                .claim("email", "ana@example.com")
                .claim("roles", List.of("LEARNER", "TRAINER"))
                .claim("status", "ACTIVE")
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(issuedAt.plus(Duration.ofMinutes(15))))
                .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY.getKeyID()).build(), claims);
            jwt.sign(new RSASSASigner(KEY));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test-kid").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer fakeService(String name) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> answer(name, exchange));
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void answer(String name, HttpExchange exchange) throws IOException {
        String body;
        String type;
        if (exchange.getRequestURI().getPath().equals("/.well-known/jwks.json")) {
            body = new JWKSet(KEY).toString(); // public key only
            type = "application/json";
        } else {
            String user = exchange.getRequestHeaders().getFirst("X-User-Id");
            String roles = exchange.getRequestHeaders().getFirst("X-User-Roles");
            body = "service=" + name
                    + "\npath=" + exchange.getRequestURI().getPath()
                    + "\nuser=" + (user == null ? "none" : user)
                    + "\nroles=" + (roles == null ? "none" : roles)
                    + "\nauth=" + (exchange.getRequestHeaders().getFirst("Authorization") != null);
            type = "text/plain";
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", type);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
