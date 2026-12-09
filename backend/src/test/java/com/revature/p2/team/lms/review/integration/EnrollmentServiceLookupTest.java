package com.revature.p2.team.lms.review.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.enrollment.service.EnrollmentService;

@ExtendWith(MockitoExtension.class)
class EnrollmentServiceLookupTest {

    private static final Long ENROLLMENT_ID = 10L;
    private static final Long COURSE_ID = 20L;
    private static final Long LEARNER_ID = 30L;

    @Mock
    private EnrollmentService enrollmentService;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private EnrollmentServiceLookup lookup;

    private Enrollment enrollment;

    @BeforeEach
    void setUp() {
        enrollment = mock(Enrollment.class);
        when(currentUser.id()).thenReturn(LEARNER_ID);
    }

    private void enrollmentWith(EnrollmentStatus status, boolean active) {
        when(enrollmentService.getEnrollment(ENROLLMENT_ID, LEARNER_ID)).thenReturn(enrollment);
        when(enrollment.isActive()).thenReturn(active);
        if (active) {
            when(enrollment.getId()).thenReturn(ENROLLMENT_ID);
            when(enrollment.getCourseId()).thenReturn(COURSE_ID);
            when(enrollment.getLearnerId()).thenReturn(LEARNER_ID);
            when(enrollment.getStatus()).thenReturn(status);
        }
    }

    @Test
    void completedEnrollmentMapsToCompletedSnapshot() {
        enrollmentWith(EnrollmentStatus.COMPLETED, true);

        EnrollmentSnapshot snapshot = lookup.findById(ENROLLMENT_ID).orElseThrow();

        assertThat(snapshot.enrollmentId()).isEqualTo(ENROLLMENT_ID);
        assertThat(snapshot.courseId()).isEqualTo(COURSE_ID);
        assertThat(snapshot.learnerId()).isEqualTo(LEARNER_ID);
        assertThat(snapshot.completed()).isTrue();
    }

    @Test
    void activeEnrollmentMapsToNotCompleted() {
        enrollmentWith(EnrollmentStatus.ACTIVE, true);

        assertThat(lookup.findById(ENROLLMENT_ID).orElseThrow().completed()).isFalse();
    }

    @Test
    void softDeletedEnrollmentIsTreatedAsMissing() {
        enrollmentWith(EnrollmentStatus.COMPLETED, false);

        assertThat(lookup.findById(ENROLLMENT_ID)).isEmpty();
    }

    @Test
    void missingEnrollmentReturnsEmpty() {
        when(enrollmentService.getEnrollment(ENROLLMENT_ID, LEARNER_ID)).thenThrow(new NotFoundException("Enrollment not found"));

        assertThat(lookup.findById(ENROLLMENT_ID)).isEmpty();
    }

    @Test
    void enrollmentOwnedBySomeoneElseIsRejected() {
        when(enrollmentService.getEnrollment(ENROLLMENT_ID, LEARNER_ID)).thenThrow(new AccessDeniedException("You do not own this enrollment."));

        assertThatThrownBy(() -> lookup.findById(ENROLLMENT_ID)).isInstanceOf(AccessDeniedException.class);
    }
}
