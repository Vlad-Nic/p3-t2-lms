package com.syskan.lms.course.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// One shared clock in UTC (the ADR stores all times in UTC).
// Code asks for the Clock instead of calling LocalDateTime.now() directly,
// so a test could swap in a fixed clock if it ever needs an exact time.
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
