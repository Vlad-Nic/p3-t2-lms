package com.syskan.lms.identity.api;

import com.syskan.lms.identity.security.RsaKeys;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// GET /.well-known/jwks.json: the PUBLIC key(s) the gateway and every service use to check our
// tokens (ADR 0002). The private key is never in this answer.
@RestController
public class JwksController {

    private final RsaKeys keys;

    public JwksController(RsaKeys keys) {
        this.keys = keys;
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> jwks() {
        return keys.publicJwkSet();
    }
}
