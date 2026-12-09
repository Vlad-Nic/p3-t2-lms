package com.revature.p2.team.lms.course.dto;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

// These check the transport envelope, not database paging or authorization.
class PageResponseTest {
    @Test
    void serializesTheEnvelopeExpectedByTheFrontendClient() {
        var page = new PageResponse<>(List.of(new CategoryResponse(3L, "Programming")), 0, 20, 1, 1);
        String json = JsonMapper.builder().build().writeValueAsString(page);
        assertTrue(json.contains("\"items\":["));
        assertTrue(json.contains("\"page\":0"));
        assertTrue(json.contains("\"size\":20"));
        assertTrue(json.contains("\"totalElements\":1"));
        assertTrue(json.contains("\"totalPages\":1"));
    }

    @Test
    void acceptsEmptyAndOutOfRangePagesWithAccurateTotals() {
        var empty = new PageResponse<>(List.of(), 0, 20, 0, 0);
        var beyondLast = new PageResponse<>(List.of(), 3, 20, 1, 1);
        assertTrue(empty.items().isEmpty());
        assertEquals(1, beyondLast.totalElements());
        assertEquals(1, beyondLast.totalPages());
    }

    @Test
    void copiesTheItemList() {
        var source = new ArrayList<>(List.of("one"));
        var page = new PageResponse<>(source, 0, 20, 1, 1);
        source.clear();
        assertEquals(List.of("one"), page.items());
        assertThrows(UnsupportedOperationException.class, () -> page.items().clear());
    }

    @Test
    void rejectsInvalidMetadataAndInconsistentCounts() {
        assertThrows(IllegalArgumentException.class, () -> new PageResponse<>(List.of(), -1, 20, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PageResponse<>(List.of(), 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PageResponse<>(List.of(), 0, 101, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PageResponse<>(List.of(), 0, 20, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new PageResponse<>(List.of(), 0, 20, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> new PageResponse<>(List.of(), 0, 20, 9_007_199_254_740_992L, 0));
        assertThrows(IllegalArgumentException.class, () -> new PageResponse<>(List.of(), 0, 20, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PageResponse<>(List.of(), 0, 20, 0, 1));
        assertThrows(NullPointerException.class, () -> new PageResponse<>(null, 0, 20, 0, 0));
    }
}
