package com.syskan.lms.identity.application;

import java.util.List;
import org.springframework.data.domain.Page;

// One page of GET /api/v1/admin/users, in the shape the P2 admin page already reads.
public record AdminUserPage(List<UserResponse> items, int page, int size, long totalItems, int totalPages) {

    static AdminUserPage from(Page<UserResponse> page) {
        return new AdminUserPage(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
