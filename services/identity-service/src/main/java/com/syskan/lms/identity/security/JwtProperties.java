package com.syskan.lms.identity.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

// identity.jwt.* from application.yml: the values every service relies on (token contract, ADR 0002).
@ConfigurationProperties(prefix = "identity.jwt")
public record JwtProperties(String issuer, String audience, Duration accessTokenTtl, String privateKeyLocation) {
}
