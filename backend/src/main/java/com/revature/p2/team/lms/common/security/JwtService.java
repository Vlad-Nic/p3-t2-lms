package com.revature.p2.team.lms.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Issues and verifies our access tokens (HS256-signed JWTs).
 * Claims: sub = user id, email, roles = ["LEARNER", ...], iat, exp.
 * Never log a token.
 */
@Service
public class JwtService {

    static final String CLAIM_EMAIL = "email";
    static final String CLAIM_ROLES = "roles";

    private final SecretKey key;
    private final JwtProperties properties;
    private final Clock clock;

    @Autowired
    public JwtService(JwtProperties properties) {
        this(properties, Clock.systemUTC());
    }

    /** Lets tests control "now" (e.g. to create an already-expired token). */
    JwtService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    /** Signs a token for this user. */
    public String issue(AuthenticatedUser user) {
        Instant now = clock.instant();
        List<String> roles = user.roles().stream().map(Enum::name).sorted().toList();
        return Jwts.builder()
                .subject(String.valueOf(user.id()))
                .claim(CLAIM_EMAIL, user.email())
                .claim(CLAIM_ROLES, roles)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.expiry())))
                .signWith(key)
                .compact();
    }

    /**
     * Verifies signature and expiry, then rebuilds the user.
     *
     * @throws JwtException if the token is invalid, tampered with or expired
     * @throws IllegalArgumentException if the token is blank or carries bad claims
     */
    public AuthenticatedUser parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();
        Long id = Long.valueOf(claims.getSubject());
        String email = claims.get(CLAIM_EMAIL, String.class);
        return new AuthenticatedUser(id, email, toRoles(claims.get(CLAIM_ROLES, Collection.class)));
    }

    /** Lifetime of a token in seconds (sent to the client as expiresIn). */
    public long expiresInSeconds() {
        return properties.expiry().toSeconds();
    }

    private static Set<RoleName> toRoles(Collection<?> raw) {
        Set<RoleName> roles = EnumSet.noneOf(RoleName.class);
        if (raw != null) {
            for (Object value : raw) {
                roles.add(RoleName.valueOf(String.valueOf(value)));
            }
        }
        return roles;
    }
}
