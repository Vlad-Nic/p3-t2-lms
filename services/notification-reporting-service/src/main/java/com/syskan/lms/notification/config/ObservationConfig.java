package com.syskan.lms.notification.config;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationPredicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.ServerRequestObservationContext;

@Configuration
public class ObservationConfig {

    @Bean
    ObservationPredicate skipActuatorObservations() {
        return ObservationConfig::isNotActuator;
    }

    static boolean isNotActuator(String name, Observation.Context context) {
        if (context instanceof ServerRequestObservationContext request) {
            return !request.getCarrier().getRequestURI().startsWith("/actuator");
        }
        return true;
    }
}
