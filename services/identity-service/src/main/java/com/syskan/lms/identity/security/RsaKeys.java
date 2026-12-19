package com.syskan.lms.identity.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Map;
import java.util.Objects;

// The signing key pair. kid = the RFC 7638 thumbprint of the public key, so the same key always
// gets the same kid and a rotated key gets a new one.
public final class RsaKeys {

    private final RSAPrivateKey privateKey;
    private final RSAPublicKey publicKey;
    private final String keyId;

    public RsaKeys(RSAPrivateKey privateKey, RSAPublicKey publicKey) {
        this.privateKey = Objects.requireNonNull(privateKey, "privateKey is required");
        this.publicKey = Objects.requireNonNull(publicKey, "publicKey is required");
        this.keyId = thumbprint(publicKey);
    }

    private static String thumbprint(RSAPublicKey publicKey) {
        try {
            return new RSAKey.Builder(publicKey).build().computeThumbprint().toString();
        } catch (JOSEException e) {
            throw new IllegalStateException("Could not compute the key id", e);
        }
    }

    // Public + private key with kid, for signing (NimbusJwtEncoder).
    public RSAKey signingJwk() {
        return new RSAKey.Builder(publicKey).privateKey(privateKey).keyID(keyId)
                .keyUse(KeyUse.SIGNATURE).algorithm(JWSAlgorithm.RS256).build();
    }

    // What /.well-known/jwks.json returns. toJSONObject() keeps public fields only: never the private key.
    public Map<String, Object> publicJwkSet() {
        return new JWKSet(signingJwk()).toJSONObject();
    }

    public RSAPublicKey publicKey() {
        return publicKey;
    }

    public String keyId() {
        return keyId;
    }
}
