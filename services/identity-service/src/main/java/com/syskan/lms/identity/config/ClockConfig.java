package com.syskan.lms.identity.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// One shared UTC clock (ADR 0001). Code asks for the Clock instead of calling Instant.now(),
// so tests can use a fixed time for token expiry and lockout.
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
