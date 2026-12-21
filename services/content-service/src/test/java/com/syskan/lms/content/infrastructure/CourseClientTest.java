package com.syskan.lms.content.infrastructure;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CourseClientTest {

    @Test
    void courseReference_shouldExposeComponents() {
        UUID id = UUID.randomUUID();
        UUID trainerId = UUID.randomUUID();

        CourseClient.CourseReference ref = new CourseClient.CourseReference(id, trainerId);

        assertEquals(id, ref.id());
        assertEquals(trainerId, ref.trainerId());
    }

    @Test
    void courseReference_shouldSupportNullComponents() {
        CourseClient.CourseReference ref = new CourseClient.CourseReference(null, null);

        assertNull(ref.id());
        assertNull(ref.trainerId());
    }

    @Test
    void courseReference_shouldImplementEqualsAndHashCode() {
        UUID id = UUID.randomUUID();
        UUID trainerId = UUID.randomUUID();

        CourseClient.CourseReference ref1 = new CourseClient.CourseReference(id, trainerId);
        CourseClient.CourseReference ref2 = new CourseClient.CourseReference(id, trainerId);
        CourseClient.CourseReference ref3 = new CourseClient.CourseReference(id, UUID.randomUUID());

        assertEquals(ref1, ref2);
        assertEquals(ref1.hashCode(), ref2.hashCode());
        assertNotEquals(ref1, ref3);
    }

    @Test
    void courseReference_shouldImplementToString() {
        UUID id = UUID.randomUUID();
        UUID trainerId = UUID.randomUUID();

        CourseClient.CourseReference ref = new CourseClient.CourseReference(id, trainerId);

        String toString = ref.toString();
        assertNotNull(toString);
        assertTrue(toString.contains(id.toString()));
        assertTrue(toString.contains(trainerId.toString()));
    }

    @Test
    void courseReference_shouldNotEqualNullOrDifferentType() {
        CourseClient.CourseReference ref =
                new CourseClient.CourseReference(UUID.randomUUID(), UUID.randomUUID());

        assertNotEquals(null, ref);
        assertNotEquals("not a CourseReference", ref);
    }
}