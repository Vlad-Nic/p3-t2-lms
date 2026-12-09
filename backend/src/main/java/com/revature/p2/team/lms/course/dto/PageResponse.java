package com.revature.p2.team.lms.course.dto;

import java.util.List;

// Module-owned page projection matching the frontend HTTP client's envelope.
// M1 can coordinate reuse/movement into common; this does not replace a shared DTO.
public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    private static final long MAX_SAFE_JSON_INTEGER = 9_007_199_254_740_991L;

    public PageResponse {
        // An empty successful page is [], never null or a masked request failure.
        items = List.copyOf(items);
        if (page < 0 || size < 1 || size > 100 ||
                totalElements < 0 || totalElements > MAX_SAFE_JSON_INTEGER || totalPages < 0) {
            throw new IllegalArgumentException("Invalid page metadata.");
        }
        // Use long arithmetic: page * size must not overflow a Java int.
        long expectedPages = totalElements / size + (totalElements % size == 0 ? 0 : 1);
        long expectedItems = Math.min(size, Math.max(0L, totalElements - (long) page * size));
        if (totalPages != expectedPages || items.size() != expectedItems) {
            throw new IllegalArgumentException("Page items and totals are inconsistent.");
        }
    }
}
