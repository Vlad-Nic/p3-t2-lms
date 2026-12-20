package com.syskan.lms.enrollment.security;

import java.time.Instant;
import java.util.*;
import java.security.*;
import java.security.interfaces.RSAPublicKey;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.*;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.*;
import static org.assertj.core.api.Assertions.*;

class JwtPolicyTest {

    private final JwtPolicy policy = new JwtPolicy();
    private static final String ISSUER = "lms-identity-service";
    private static final String SUBJECT = UUID.randomUUID().toString();

    @Test
    void acceptsValidActiveUserAndRejectsInvalidClaims() {

        assertThat(policy.validate(valid().build()).hasErrors()).isFalse();
        invalid(valid().claims(c -> c.remove("aud")));
        invalid(valid().audience(List.of("other")));
        invalid(valid().audience(List.of("lms-api", "other-api")));
        invalid(valid().claims(c -> c.remove("exp")));
        invalid(valid().expiresAt(Instant.now().minusSeconds(120)));
        invalid(valid().claim("status", "INACTIVE"));
        invalid(valid().claims(c -> c.remove("roles")));
        invalid(valid().claim("roles", List.of()));
        invalid(valid().claim("roles", List.of(1)));
        invalid(valid().claim("roles", List.of("UNKNOWN")));
        invalid(valid().claim("roles", List.of("ROLE_ADMIN")));
        invalid(valid().claim("roles", List.of("admin")));
        invalid(valid().claim("roles", List.of("LEARNER", "UNKNOWN")));
        assertThat(policy.validate(valid().claim("roles", List.of("ADMIN", "TRAINER", "LEARNER"))
                .build()).hasErrors()).isFalse();
        invalid(valid().claims(c -> c.remove("sub")));
        invalid(valid().subject("not-a-uuid"));
        invalid(valid().subject("1-1-1-1-1"));
        assertThat(JwtPolicy.forIssuer(ISSUER).validate(valid().issuer("https://wrong.example.test").build())
                .hasErrors()).isTrue();
        assertThat(JwtPolicy.forIssuer(ISSUER).validate(valid().build()).hasErrors()).isFalse();
    }

    @Test
    void signedJwtRequiresMatchingRsaKeyAndIssuer() throws Exception {

        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair trusted = generator.generateKeyPair(), other = generator.generateKeyPair();

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) trusted.getPublic()).build();
        decoder.setJwtValidator(JwtPolicy.forIssuer(ISSUER));

        assertThat(decoder.decode(signed(trusted, ISSUER)).getSubject()).isEqualTo(SUBJECT);

        assertThatThrownBy(() -> decoder.decode(signed(other, ISSUER))).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decoder.decode(signed(trusted, "https://wrong.example.test")))
                .isInstanceOf(JwtException.class);
    }

    private Jwt.Builder valid() {

        return Jwt.withTokenValue("test").header("alg", "RS256").issuer(ISSUER).subject(SUBJECT)
                .audience(List.of("lms-api")).expiresAt(Instant.now().plusSeconds(300))
                .claim("roles", List.of("LEARNER")).claim("status", "ACTIVE");
    }

    private void invalid(Jwt.Builder builder) {

        assertThat(policy.validate(builder.build()).hasErrors()).isTrue();
    }

    private String signed(KeyPair pair, String issuer) throws JOSEException {

        Instant issuedAt = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder().issuer(issuer).subject(SUBJECT)
                .audience("lms-api").issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(issuedAt.plusSeconds(900)))
                .jwtID(UUID.randomUUID().toString())
                .claim("email", "learner@example.com")
                .claim("roles", List.of("LEARNER")).claim("status", "ACTIVE").build();

        SignedJWT token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID("identity-test-key").build(), claims);
        token.sign(new RSASSASigner(pair.getPrivate()));

        return token.serialize();
    }
}
