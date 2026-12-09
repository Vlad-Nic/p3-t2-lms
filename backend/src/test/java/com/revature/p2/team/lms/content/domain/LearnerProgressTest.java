package com.revature.p2.team.lms.content.domain;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class LearnerProgressTest {

    private static final Long LEARNER_ID = 42L;
    private static final Long CREATED_BY = 7L;

    @Mock
    private Lesson lesson;

    private LearnerProgress progress;

    @BeforeEach
    void setUp() {
        progress = new LearnerProgress(LEARNER_ID, lesson, CREATED_BY);
    }

    // ------------------------------------------------------------------
    // Constructor
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Constructor")
    class ConstructorTests {

        @Test
        @DisplayName("should populate learnerId, lesson, and createdBy from constructor args")
        void constructorPopulatesFields() {
            assertEquals(LEARNER_ID, progress.getLearnerId());
            assertSame(lesson, progress.getLesson());
            assertEquals(CREATED_BY, progress.getCreatedBy());
        }

        @Test
        @DisplayName("should default status to NOT_STARTED")
        void constructorDefaultsStatus() {
            assertEquals(ProgressStatus.NOT_STARTED, progress.getStatus());
        }

        @Test
        @DisplayName("should default progressPercent to 0")
        void constructorDefaultsProgressPercent() {
            assertEquals(0, progress.getProgressPercent());
        }

        @Test
        @DisplayName("should leave startedAt null by default")
        void constructorDefaultsStartedAtNull() {
            assertNull(progress.getStartedAt());
        }

        @Test
        @DisplayName("should leave completedAt null by default")
        void constructorDefaultsCompletedAtNull() {
            assertNull(progress.getCompletedAt());
        }
    }

    // ------------------------------------------------------------------
    // Getters / Setters
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Getters and Setters")
    class AccessorTests {

        @Test
        @DisplayName("getLearnerId/setLearnerId round-trip")
        void learnerIdRoundTrip() {
            progress.setLearnerId(99L);
            assertEquals(99L, progress.getLearnerId());
        }

        @Test
        @DisplayName("getLesson/setLesson round-trip")
        void lessonRoundTrip() {
            Lesson other = org.mockito.Mockito.mock(Lesson.class);
            progress.setLesson(other);
            assertSame(other, progress.getLesson());
        }

        @Test
        @DisplayName("getStatus/setStatus round-trip")
        void statusRoundTrip() {
            progress.setStatus(ProgressStatus.IN_PROGRESS);
            assertEquals(ProgressStatus.IN_PROGRESS, progress.getStatus());
        }

        @Test
        @DisplayName("getProgressPercent/setProgressPercent round-trip")
        void progressPercentRoundTrip() {
            progress.setProgressPercent(50);
            assertEquals(50, progress.getProgressPercent());
        }

        @Test
        @DisplayName("getStartedAt/setStartedAt round-trip")
        void startedAtRoundTrip() {
            Instant now = Instant.now();
            progress.setStartedAt(now);
            assertEquals(now, progress.getStartedAt());
        }

        @Test
        @DisplayName("getCompletedAt/setCompletedAt round-trip")
        void completedAtRoundTrip() {
            Instant now = Instant.now();
            progress.setCompletedAt(now);
            assertEquals(now, progress.getCompletedAt());
        }
    }

    // ------------------------------------------------------------------
    // Lifecycle callbacks
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("JPA lifecycle callbacks")
    class LifecycleTests {

        @Test
        @DisplayName("onCreate should set both createdAt and updatedAt to the same instant")
        void onCreateSetsTimestamps() {
            assertNull(progress.getCreatedAt());
            assertNull(progress.getUpdatedAt());

            progress.onCreate();

            assertNotNull(progress.getCreatedAt());
            assertNotNull(progress.getUpdatedAt());
            assertEquals(progress.getCreatedAt(), progress.getUpdatedAt());
        }

        @Test
        @DisplayName("onUpdate should refresh updatedAt")
        void onUpdateRefreshesUpdatedAt() throws Exception {
            // Seed createdAt/updatedAt with an old value via reflection
            Instant old = Instant.parse("2020-01-01T00:00:00Z");
            setField(progress, "createdAt", old);
            setField(progress, "updatedAt", old);

            progress.onUpdate();

            assertEquals(old, progress.getCreatedAt(), "createdAt must remain unchanged");
            assertNotNull(progress.getUpdatedAt());
            assertTrue(progress.getUpdatedAt().isAfter(old),
                    "updatedAt must be refreshed to a later instant");
        }

        @Test
        @DisplayName("onCreate then onUpdate produces strictly increasing updatedAt")
        void createThenUpdateOrdering() throws Exception {
            progress.onCreate();
            Instant created = progress.getCreatedAt();
            Instant firstUpdate = progress.getUpdatedAt();
            assertEquals(created, firstUpdate);

            // Force an observable delta
            Thread.sleep(2);
            progress.onUpdate();

            assertEquals(created, progress.getCreatedAt());
            assertTrue(progress.getUpdatedAt().isAfter(firstUpdate));
        }
    }

    // ------------------------------------------------------------------
    // getId
    // ------------------------------------------------------------------

    @Test
    @DisplayName("getId is null before persistence and reflects assigned id afterwards")
    void idAccessor() throws Exception {
        assertNull(progress.getId());

        setField(progress, "id", 123L);
        assertEquals(123L, progress.getId());
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Reflection helper to populate fields that have no public setter
     * (id, createdAt, updatedAt). Required to exercise the corresponding
     * getters and to set up state for the onUpdate test.
     */
    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}