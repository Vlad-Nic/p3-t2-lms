package com.syskan.lms.course.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class IdentityJwtValidatorTest {
    private static final String ISSUER = "lms-identity-service";
    private static final String AUDIENCE = "lms-api";
    private static final String SUBJECT = UUID.randomUUID().toString();

    private final IdentityJwtValidator validator = new IdentityJwtValidator(ISSUER, AUDIENCE);

    @Test
    void acceptsValidClaimsAndAnAudienceListContainingLmsApi() {
        Jwt jwt = valid().audience(List.of(AUDIENCE, "another-api")).build();

        assertThat(validator.validate(jwt).hasErrors()).isFalse();
    }

    @Test
    void rejectsWrongIssuerOrMissingRequiredAudience() {
        invalid(valid().issuer("https://wrong.example.test"));
        invalid(valid().audience(List.of("another-api")));
        invalid(valid().claims(claims -> claims.remove("aud")));
    }

    @Test
    void requiresAnUnexpiredExpirationClaim() {
        Instant expiredAt = Instant.now().minusSeconds(120);
        invalid(valid().issuedAt(expiredAt.minusSeconds(60)).expiresAt(expiredAt));
        invalid(valid().claims(claims -> claims.remove("exp")));
    }

    @Test
    void requiresActiveAccountStatus() {
        invalid(valid().claim("status", "INACTIVE"));
        invalid(valid().claims(claims -> claims.remove("status")));
    }

    @Test
    void requiresKnownRolesAndCanonicalUuidSubject() {
        invalid(valid().claims(claims -> claims.remove("roles")));
        invalid(valid().claim("roles", List.of()));
        invalid(valid().claim("roles", List.of("LEARNER", "UNKNOWN")));
        invalid(valid().claim("roles", List.of("ROLE_ADMIN")));
        invalid(valid().claims(claims -> claims.remove("sub")));
        invalid(valid().subject("not-a-uuid"));
    }

    @Test
    void decoderRejectsAnInvalidSignatureAndIssuer() throws Exception {
        KeyPair trusted = rsaKeyPair();
        KeyPair untrusted = rsaKeyPair();
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) trusted.getPublic()).build();
        decoder.setJwtValidator(validator);

        assertThat(decoder.decode(signed(trusted, ISSUER)).getSubject()).isEqualTo(SUBJECT);
        assertThatThrownBy(() -> decoder.decode(signed(untrusted, ISSUER))).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decoder.decode(signed(trusted, "https://wrong.example.test")))
                .isInstanceOf(JwtException.class);
    }

    private Jwt.Builder valid() {
        Instant now = Instant.now();
        return Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .issuer(ISSUER)
                .subject(SUBJECT)
                .audience(List.of(AUDIENCE))
                .issuedAt(now.minusSeconds(10))
                .expiresAt(now.plusSeconds(300))
                .claim("roles", List.of("LEARNER"))
                .claim("status", "ACTIVE");
    }

    private void invalid(Jwt.Builder builder) {
        assertThat(validator.validate(builder.build()).hasErrors()).isTrue();
    }

    private KeyPair rsaKeyPair() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private String signed(KeyPair pair, String issuer) throws JOSEException {
        Instant issuedAt = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(SUBJECT)
                .audience(List.of(AUDIENCE))
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(issuedAt.plusSeconds(300)))
                .claim("roles", List.of("LEARNER"))
                .claim("status", "ACTIVE")
                .build();

        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("identity-test-key").build(), claims);
        token.sign(new RSASSASigner(pair.getPrivate()));
        return token.serialize();
    }
}
