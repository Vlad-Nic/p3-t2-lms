package com.syskan.lms.identity.security;

import com.syskan.lms.identity.application.TokenResponse;
import com.syskan.lms.identity.application.UserResponse;
import com.syskan.lms.identity.domain.RoleName;
import com.syskan.lms.identity.domain.User;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

// Issues the RS256 access token. Its exact shape is the token contract (ADR 0002):
// iss, aud, sub (user UUID), email, roles (uppercase array, no ROLE_ prefix), status, jti, iat, exp.
@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final RsaKeys keys;
    private final Clock clock;

    public TokenService(JwtEncoder encoder, JwtProperties properties, RsaKeys keys, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.keys = keys;
        this.clock = clock;
    }

    public TokenResponse issue(User user) {
        // JWT times are whole seconds.
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        List<String> roles = user.roleNames().stream().map(RoleName::name).sorted().toList();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .audience(List.of(properties.audience()))
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("roles", roles)
                .claim("status", user.getStatus().name())
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTokenTtl()))
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(keys.keyId()).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", properties.accessTokenTtl().toSeconds(), UserResponse.from(user));
    }
}
