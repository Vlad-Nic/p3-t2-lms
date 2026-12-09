
package com.revature.p2.team.lms.enrollment;

import com.revature.p2.team.lms.enrollment.enums.EnrollmentStatus;
import com.revature.p2.team.lms.enrollment.model.Enrollment;
import com.revature.p2.team.lms.common.model.AuditableEntity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class EnrollmentTest {

    @Test
    void persistenceCallbacks_shouldInitializeAndUpdateAuditTimestamps() {
        Enrollment entity = BeanUtils.instantiateClass(Enrollment.class);
        assertNull(entity.getCreatedAt());
        assertNull(entity.getModifiedAt());

        LocalDateTime beforePersist = LocalDateTime.now();
        ReflectionTestUtils.invokeMethod(entity, "onCreate");

        LocalDateTime createdAt = entity.getCreatedAt();
        assertNotNull(createdAt);
        assertFalse(createdAt.isBefore(beforePersist));
        assertFalse(createdAt.isAfter(LocalDateTime.now()));
        assertEquals(createdAt, entity.getModifiedAt());

        ReflectionTestUtils.setField(entity, "modifiedAt", createdAt.minusDays(1));
        LocalDateTime beforeUpdate = LocalDateTime.now();
        ReflectionTestUtils.invokeMethod(entity, "onUpdate");

        assertEquals(createdAt, entity.getCreatedAt());
        assertFalse(entity.getModifiedAt().isBefore(beforeUpdate));
        assertFalse(entity.getModifiedAt().isAfter(LocalDateTime.now()));
    }

    @Test
    void constructor_initializesNewEnrollment() {

        LocalDateTime before = LocalDateTime.now();

        Enrollment enrollment = new Enrollment(10L, 100L);

        LocalDateTime after = LocalDateTime.now();

        assertNull(enrollment.getId());

        assertEquals(10L, enrollment.getLearnerId());
        assertEquals(100L, enrollment.getCourseId());

        assertEquals(
                EnrollmentStatus.ACTIVE,
                enrollment.getStatus());

        assertTrue(enrollment.isActive());

        LocalDateTime enrolledAt = enrollment.getEnrolledAt();

        assertTrue(
                !enrolledAt.isBefore(before)
                        && !enrolledAt.isAfter(after));
    }

    @Test
    void setStatus_updatesEnrollmentStatus() {

        Enrollment enrollment = new Enrollment(10L, 100L);

        enrollment.setStatus(EnrollmentStatus.COMPLETED);

        assertEquals(
                EnrollmentStatus.COMPLETED,
                enrollment.getStatus());
    }

    @Test
    void setActive_supportsSoftDeletion() {

        Enrollment enrollment = new Enrollment(10L, 100L);

        assertTrue(enrollment.isActive());

        enrollment.setActive(false);

        assertFalse(enrollment.isActive());
    }

    @Test
    void constructor_initializesDefaultAuditUsers() {

        Enrollment enrollment = new Enrollment(10L, 100L);

        assertEquals("system", enrollment.getCreatedBy());
        assertEquals("system", enrollment.getModifiedBy());
    }

    @Test
    void setters_updateAuditUsers() {

        Enrollment enrollment = new Enrollment(10L, 100L);

        enrollment.setCreatedBy("creator");
        enrollment.setModifiedBy("modifier");

        assertEquals("creator", enrollment.getCreatedBy());
        assertEquals("modifier", enrollment.getModifiedBy());
    }

    @Test
    void enrollment_shouldExtendSharedAuditableEntity() {

        assertEquals(
                AuditableEntity.class,
                Enrollment.class.getSuperclass());
    }

    @Test
    void cancel_shouldSetCancelledStatusAndDeactivateEnrollment() {

        Enrollment enrollment = new Enrollment(10L, 100L);

        enrollment.cancel();

        assertEquals(EnrollmentStatus.CANCELLED, enrollment.getStatus());
        assertFalse(enrollment.isActive());
    }

    @Test
    void reactivate_shouldSetActiveStatusAndActivateEnrollment() {

        Enrollment enrollment = new Enrollment(10L, 100L);

        enrollment.setStatus(EnrollmentStatus.CANCELLED);
        enrollment.setActive(false);

        enrollment.reactivate();

        assertEquals(EnrollmentStatus.ACTIVE, enrollment.getStatus());
        assertTrue(enrollment.isActive());
    }

    @Test
    void cancel_shouldBeIdempotent() {

        Enrollment enrollment = new Enrollment(10L, 100L);

        enrollment.cancel();
        enrollment.cancel();

        assertEquals(EnrollmentStatus.CANCELLED, enrollment.getStatus());
        assertFalse(enrollment.isActive());
    }

    @Test
    void reactivate_shouldPreserveOriginalEnrollmentDate() {

        Enrollment enrollment = new Enrollment(10L, 100L);

        LocalDateTime originalEnrolledAt = enrollment.getEnrolledAt();

        enrollment.cancel();
        enrollment.reactivate();

        assertEquals(originalEnrolledAt, enrollment.getEnrolledAt());
    }
}
