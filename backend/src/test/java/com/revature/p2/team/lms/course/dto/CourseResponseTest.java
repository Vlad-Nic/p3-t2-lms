package com.revature.p2.team.lms.course.dto;

import static org.junit.jupiter.api.Assertions.*;

import com.revature.p2.team.lms.course.enums.CourseStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

// Pure DTO tests: no Spring context, database, authentication or network requests.
class CourseResponseTest {
    private static final Instant CREATED = Instant.parse("2026-01-01T12:00:00Z");
    private static final Instant MODIFIED = Instant.parse("2026-01-02T12:00:00Z");
    private final JsonMapper mapper = JsonMapper.builder().build();

    private CourseResponse response(
            List<CourseObjectiveResponse> objectives,
            List<CoursePrerequisiteResponse> prerequisites
    ) {
        return new CourseResponse(
                101L, "Java Basics", "Java fundamentals.",
                new CategoryResponse(3L, "Programming"),
                new TrainerSummaryResponse(12L, "Demo Trainer"),
                objectives, prerequisites, CourseStatus.PUBLISHED, true, CREATED, MODIFIED
        );
    }

    @Test
    void serializesDetailFieldsExpectedByTheFrontend() {
        CourseResponse value = response(
                List.of(new CourseObjectiveResponse(1001L, 1, "Explain variables.")),
                List.of(new CoursePrerequisiteResponse(100L, "Programming Fundamentals"))
        );
        String json = mapper.writeValueAsString(value);
        // Assert JSON structure, never incidental object-property ordering.
        Map<?, ?> payload = mapper.readValue(json, Map.class);
        Map<?, ?> category = (Map<?, ?>) payload.get("category");
        Map<?, ?> trainer = (Map<?, ?>) payload.get("trainer");
        Map<?, ?> objective = (Map<?, ?>) ((List<?>) payload.get("objectives")).getFirst();
        Map<?, ?> prerequisite = (Map<?, ?>) ((List<?>) payload.get("prerequisites")).getFirst();
        assertAll(
                () -> assertEquals(Set.of("id", "title", "description", "category", "trainer",
                        "objectives", "prerequisites", "status", "isActive", "createdAt", "modifiedAt"), payload.keySet()),
                () -> assertEquals(101L, ((Number) payload.get("id")).longValue()),
                () -> assertEquals(Set.of("id", "name"), category.keySet()),
                () -> assertEquals("Programming", category.get("name")),
                () -> assertEquals(Set.of("id", "displayName"), trainer.keySet()),
                () -> assertEquals("Demo Trainer", trainer.get("displayName")),
                () -> assertEquals(1, ((Number) objective.get("position")).intValue()),
                () -> assertEquals(100L, ((Number) prerequisite.get("id")).longValue()),
                () -> assertEquals("PUBLISHED", payload.get("status")),
                () -> assertEquals(Boolean.TRUE, payload.get("isActive")),
                () -> assertEquals("2026-01-01T12:00:00Z", payload.get("createdAt")),
                () -> assertEquals("2026-01-02T12:00:00Z", payload.get("modifiedAt"))
        );
    }

    @Test
    void copiesChildCollectionsAndRetainsTheirOrder() {
        var first = new CourseObjectiveResponse(1001L, 1, "First objective.");
        var second = new CourseObjectiveResponse(1002L, 2, "Second objective.");
        var objectives = new ArrayList<>(List.of(first, second));
        var prerequisites = new ArrayList<>(List.of(new CoursePrerequisiteResponse(100L, "Earlier course")));
        CourseResponse value = response(objectives, prerequisites);
        objectives.clear();
        prerequisites.clear();
        assertEquals(List.of(first, second), value.objectives());
        assertEquals(1, value.prerequisites().size());
        assertThrows(UnsupportedOperationException.class, () -> value.objectives().clear());
        assertThrows(UnsupportedOperationException.class, () -> value.prerequisites().clear());
    }

    @Test
    void permitsExplicitEmptyCollectionsAndUnassignedDraftMetadata() {
        var draft = new CourseResponse(
                101L, "Draft", "Work in progress.", null, null,
                List.of(), List.of(), CourseStatus.DRAFT, true, CREATED, MODIFIED
        );
        String json = mapper.writeValueAsString(draft);
        assertTrue(json.contains("\"objectives\":[]"));
        assertTrue(json.contains("\"prerequisites\":[]"));
        assertNull(draft.category());
        assertNull(draft.trainer());
    }

    @Test
    void rejectsNullChildCollectionsRatherThanInventingEmptyResults() {
        assertThrows(NullPointerException.class, () -> response(null, List.of()));
        assertThrows(NullPointerException.class, () -> response(List.of(), null));
    }

    @Test
    void summarySerializesSoftDeleteFlagWithoutChildCollections() {
        var summary = new CourseSummaryResponse(
                101L, "Java Basics", "Java fundamentals.",
                new CategoryResponse(3L, "Programming"),
                new TrainerSummaryResponse(12L, "Demo Trainer"),
                CourseStatus.PUBLISHED, true
        );
        String json = mapper.writeValueAsString(summary);
        assertTrue(json.contains("\"isActive\":true"));
        assertFalse(json.contains("\"active\":"));
        assertFalse(json.contains("\"objectives\":"));
        assertFalse(json.contains("\"prerequisites\":"));
    }
}
