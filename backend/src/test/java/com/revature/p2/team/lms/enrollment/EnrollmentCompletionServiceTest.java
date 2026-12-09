package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.content.service.ContentService;
import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.enrollment.repository.EnrollmentRepository;
import com.revature.p2.team.lms.enrollment.service.AssessmentAccessService;
import com.revature.p2.team.lms.enrollment.service.EnrollmentCompletionService;
import com.revature.p2.team.lms.enrollment.service.EnrollmentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EnrollmentCompletionServiceTest {
    @Mock AssessmentAccessService access;
    @Mock EnrollmentService enrollmentService;
    @Mock EnrollmentRepository repository;
    @Mock ContentService contentService;
    @InjectMocks EnrollmentCompletionService service;

    private Enrollment enrollment(EnrollmentStatus status, boolean complete) {
        var enrollment = new Enrollment(10L, 20L);
        enrollment.setStatus(status);
        when(enrollmentService.requireActiveEnrollment(10L, 20L)).thenReturn(enrollment);
        when(contentService.isCourseComplete(10L, 20L)).thenReturn(complete);
        return enrollment;
    }

    @Test void requiredLessonsCompleteTransitionsToCompleted() {
        var enrollment = enrollment(EnrollmentStatus.ACTIVE, true);
        assertEquals(EnrollmentStatus.COMPLETED, service.synchronizeCompletion(10L, 20L));
        assertEquals(EnrollmentStatus.COMPLETED, enrollment.getStatus());
        verify(repository).save(enrollment);
    }

    @Test void incompleteCourseRemainsActiveWithoutExtraWrite() {
        enrollment(EnrollmentStatus.ACTIVE, false);
        assertEquals(EnrollmentStatus.ACTIVE, service.synchronizeCompletion(10L, 20L));
        verifyNoInteractions(repository);
    }

    @Test void completedCourseRemainsCompletedWithoutExtraWrite() {
        enrollment(EnrollmentStatus.COMPLETED, true);
        assertEquals(EnrollmentStatus.COMPLETED, service.synchronizeCompletion(10L, 20L));
        verifyNoInteractions(repository);
    }

    @Test void completionIsRecalculatedIfRequiredProgressIsReset() {
        var enrollment = enrollment(EnrollmentStatus.COMPLETED, false);
        assertEquals(EnrollmentStatus.ACTIVE, service.synchronizeCompletion(10L, 20L));
        verify(repository).save(enrollment);
    }

    @Test void inactiveLearnerCannotTriggerCompletion() {
        doThrow(new AccessDeniedException("Inactive learner")).when(access).requireActiveLearner(10L);
        assertThrows(AccessDeniedException.class, () -> service.synchronizeCompletion(10L, 20L));
        verifyNoInteractions(enrollmentService, contentService, repository);
    }

    @Test void cancelledOrMissingEnrollmentCannotTriggerCompletion() {
        when(enrollmentService.requireActiveEnrollment(10L, 20L)).thenThrow(new AccessDeniedException("No enrollment"));
        assertThrows(AccessDeniedException.class, () -> service.synchronizeCompletion(10L, 20L));
        verifyNoInteractions(contentService, repository);
    }
}
