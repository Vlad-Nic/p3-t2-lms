package com.syskan.lms.notification.messaging;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class EventMetrics {

    static final String CONSUMED = "lms.events.consumed";
    static final String SAGA_OUTCOMES = "lms.saga.outcomes";

    private static final Pattern REASON_CODE = Pattern.compile("[A-Z0-9_]{1,40}");

    private final MeterRegistry registry;

    public EventMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void processed(LmsEvent event) {
        afterCommit(() -> {
            consumed(event, false);
            String outcome = switch (event.eventType()) {
                case "EnrollmentConfirmed" -> "confirmed";
                case "EnrollmentRejected" -> "rejected";
                default -> null;
            };
            if (outcome != null) {
                Counter.builder(SAGA_OUTCOMES)
                        .description("Enrollment saga outcomes seen on lms.enrollment.events")
                        .tag("outcome", outcome)
                        .tag("reason", reason(event))
                        .register(registry)
                        .increment();
            }
        });
    }

    public void duplicate(LmsEvent event) {
        afterCommit(() -> consumed(event, true));
    }

    private void consumed(LmsEvent event, boolean duplicate) {
        Counter.builder(CONSUMED)
                .description("Kafka events handled by notification-reporting-service")
                .tag("type", event.eventType())
                .tag("duplicate", String.valueOf(duplicate))
                .register(registry)
                .increment();
    }

    static String reason(LmsEvent event) {
        String reason = event.optionalText("reason");
        if (reason == null) {
            return "none";
        }
        return REASON_CODE.matcher(reason).matches() ? reason : "OTHER";
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
