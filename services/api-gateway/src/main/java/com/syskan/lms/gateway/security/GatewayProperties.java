package com.syskan.lms.gateway.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

// gateway.* in application.yml. No secrets here: the gateway only needs the PUBLIC keys (JWKS).
@ConfigurationProperties("gateway")
public record GatewayProperties(JwtSettings jwt, CorsSettings cors) {

    public record JwtSettings(String issuer, String audience, String jwkSetUri) {
    }

    public record CorsSettings(List<String> allowedOrigins) {
    }
}
