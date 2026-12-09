package com.revature.p2.team.lms.identity.dto;

import java.util.List;

/** One page of users for the admin list. page is zero-based. */
public record AdminUserPage(
        List<AdminUserResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages) {

    public AdminUserPage {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
