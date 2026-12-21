package com.syskan.lms.enrollment.application;

import com.syskan.lms.enrollment.common.ApiException;
import com.syskan.lms.enrollment.infrastructure.LessonContentClient.LessonContent;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

@Component
public class AiDependencyGuard {
    private final CircuitBreakerFactory<?, ?> breakers;

    public AiDependencyGuard(CircuitBreakerFactory<?, ?> breakers) {
        this.breakers = breakers;
    }

    <T> T call(String dependency, Supplier<T> action) {
        return breakers.create(dependency).run(action, failure -> {
            // Do not expose provider errors, prompts, credentials or stack traces.
            throw AiDraftParser.unavailable();
        });
    }

    private record LessonResult(LessonContent content, ApiException error) {}

    LessonContent lesson(Supplier<LessonContent> action) {
        // Normal access/not-found responses should not contribute to breaker failures.
        // Return them as data across the time-limited boundary, then rethrow on the caller.
        LessonResult result = call("ai-content", () -> {
            try {
                return new LessonResult(action.get(), null);
            } catch (ApiException ex) {
                if (ex.getStatus() == HttpStatus.FORBIDDEN || ex.getStatus() == HttpStatus.NOT_FOUND) {
                    return new LessonResult(null, ex);
                }
                throw ex;
            }
        });
        if (result.error() != null) throw result.error();
        return result.content();
    }
}
