package com.syskan.lms.identity.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

// The private key comes from a secret file; the public key and kid are derived from it.
class RsaKeyLoaderTest {

    private final DefaultResourceLoader resources = new DefaultResourceLoader();

    @Test
    void noLocationMeansARandomKeyForDevAndTests() {
        RsaKeys first = RsaKeyLoader.load(null, resources);
        RsaKeys second = RsaKeyLoader.load("  ", resources);

        assertThat(first.keyId()).isNotBlank();
        assertThat(first.keyId()).isNotEqualTo(second.keyId());
    }

    @Test
    void loadsAPkcs8PemFileAndDerivesThePublicKey(@TempDir Path dir) throws Exception {
        KeyPair pair = newPair();
        Path file = dir.resolve("jwt_private.pem");
        Files.writeString(file, pem(pair));

        RsaKeys keys = RsaKeyLoader.load("file:" + file.toAbsolutePath(), resources);

        assertThat(keys.publicKey().getModulus()).isEqualTo(((RSAPublicKey) pair.getPublic()).getModulus());
        // Same key = same kid, so tokens stay valid across restarts.
        assertThat(keys.keyId()).isEqualTo(
                new RsaKeys((RSAPrivateKey) pair.getPrivate(), (RSAPublicKey) pair.getPublic()).keyId());
    }

    @Test
    void missingFileFailsWithTheLocationButNoKeyContent() {
        assertThatThrownBy(() -> RsaKeyLoader.load("file:/does/not/exist.pem", resources))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read the JWT private key from file:/does/not/exist.pem");
    }

    @Test
    void somethingThatIsNotAKeyIsRejected() {
        assertThatThrownBy(() -> RsaKeyLoader.fromPem("-----BEGIN PRIVATE KEY-----\nnot base64!\n-----END PRIVATE KEY-----"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The JWT private key is not a PKCS#8 RSA key");
        assertThatThrownBy(() -> RsaKeyLoader.fromPem(Base64.getEncoder().encodeToString(new byte[] {1, 2, 3})))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void jwksHoldsOnlyThePublicKey() {
        RsaKeys keys = RsaKeyLoader.generate();

        Map<String, Object> jwks = keys.publicJwkSet();

        assertThat(jwks).containsKey("keys");
        @SuppressWarnings("unchecked")
        Map<String, Object> key = ((java.util.List<Map<String, Object>>) jwks.get("keys")).get(0);
        assertThat(key).containsEntry("kty", "RSA").containsEntry("kid", keys.keyId())
                .containsEntry("alg", "RS256").containsEntry("use", "sig")
                .containsKeys("n", "e")
                // d, p, q... are private parts and must never be published.
                .doesNotContainKeys("d", "p", "q");
    }

    @Test
    void keysAreRequired() {
        RSAPublicKey publicKey = RsaKeyLoader.generate().publicKey();
        assertThatThrownBy(() -> new RsaKeys(null, publicKey)).isInstanceOf(NullPointerException.class);
    }

    private static KeyPair newPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static String pem(KeyPair pair) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(pair.getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----\n";
    }
}
