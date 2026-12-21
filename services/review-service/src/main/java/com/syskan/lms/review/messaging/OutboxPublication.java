package com.syskan.lms.review.messaging;

import com.syskan.lms.review.domain.OutboxEvent;
import com.syskan.lms.review.infrastructure.OutboxRepository;
import io.micrometer.tracing.CurrentTraceContext;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import java.util.HexFormat;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Service
public class OutboxPublication {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublication.class);
    private static final Pattern TRACE_ID = Pattern.compile("[0-9a-f]{32}");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final int maxAttempts;
    private final long retryDelayMs;
    private final long ackTimeoutMs;
    private final Tracer tracer;

    @Autowired
    public OutboxPublication(OutboxRepository outbox, KafkaTemplate<String, String> kafka,
            ObjectProvider<Tracer> tracer,
            @Value("${lms.outbox.max-attempts}") int maxAttempts,
            @Value("${lms.outbox.retry-delay-ms}") long retryDelayMs,
            @Value("${lms.outbox.ack-timeout-ms}") long ackTimeoutMs) {
        this(outbox, kafka, tracer.getIfAvailable(() -> Tracer.NOOP), maxAttempts, retryDelayMs, ackTimeoutMs);
    }

    OutboxPublication(OutboxRepository outbox, KafkaTemplate<String, String> kafka, Tracer tracer,
            int maxAttempts, long retryDelayMs, long ackTimeoutMs) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.tracer = tracer;
        this.maxAttempts = maxAttempts;
        this.retryDelayMs = retryDelayMs;
        this.ackTimeoutMs = ackTimeoutMs;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean publish(UUID id) {
        OutboxEvent event = outbox.findByIdForUpdate(id).orElse(null);
        if (event == null || !event.isDue(Instant.now())) {
            return false;
        }
        try (CurrentTraceContext.Scope scope = continueTrace(traceIdOf(event.getPayload()))) {
            kafka.send(event.getTopic(), event.getMessageKey().toString(), event.getPayload())
                    .get(ackTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted waiting for Kafka acknowledgment", e);
        } catch (ExecutionException | TimeoutException | RuntimeException e) {
            event.recordFailure(Instant.now().plusMillis(retryDelayMs), maxAttempts);
            log.warn("Outbox publication failed eventId={} status={} attempts={} error={}",
                    id, event.getStatus(), event.getRetryCount(), e.getClass().getSimpleName());
            return false;
        }
        event.markSent(Instant.now());
        return true;
    }

    CurrentTraceContext.Scope continueTrace(String traceId) {
        if (traceId == null) {
            return () -> { };
        }
        TraceContext parent = tracer.traceContextBuilder()
                .traceId(traceId)
                .spanId(HexFormat.of().toHexDigits(ThreadLocalRandom.current().nextLong()))
                .sampled(true)
                .build();
        return tracer.currentTraceContext().newScope(parent);
    }

    static String traceIdOf(String envelope) {
        try {
            String traceId = JSON.readTree(envelope).path("traceId").asString(null);
            return traceId != null && TRACE_ID.matcher(traceId).matches() ? traceId : null;
        } catch (JacksonException e) {
            return null;
        }
    }
}
