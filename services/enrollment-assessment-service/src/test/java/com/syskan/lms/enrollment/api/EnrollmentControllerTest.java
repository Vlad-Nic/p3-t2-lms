package com.syskan.lms.enrollment.api;

import com.syskan.lms.enrollment.application.EnrollmentSagaService;
import com.syskan.lms.enrollment.common.ApiException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnrollmentControllerTest {
    @Test
    void disabledRequestsDoNotCreateData() {
        var service = mock(EnrollmentSagaService.class);
        var controller = new EnrollmentController(service, false);
        assertThatThrownBy(() -> controller.request(UUID.randomUUID(), null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("ENROLLMENT_REQUESTS_DISABLED"));
        verifyNoInteractions(service);
    }
}
