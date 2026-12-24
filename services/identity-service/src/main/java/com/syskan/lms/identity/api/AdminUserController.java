package com.syskan.lms.identity.api;

import com.syskan.lms.identity.application.AdminUserPage;
import com.syskan.lms.identity.application.AdminUserService;
import com.syskan.lms.identity.application.RolesRequest;
import com.syskan.lms.identity.application.StatusRequest;
import com.syskan.lms.identity.application.UserResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Admin user management for the Manage Users page. ADMIN only: anyone else gets 403.
// The admin's own id comes from the token sub, so the "not yourself" rules cannot be skipped.
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    static final int MAX_PAGE_SIZE = 100;

    private final AdminUserService admin;

    public AdminUserController(AdminUserService admin) {
        this.admin = admin;
    }

    // Out-of-range paging is clamped instead of rejected, like P2.
    @GetMapping
    public AdminUserPage list(@RequestParam(defaultValue = "") String search,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size) {
        return admin.list(search, Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }

    @PatchMapping("/{id}/status")
    public UserResponse status(@PathVariable UUID id, @Valid @RequestBody StatusRequest body,
                               @AuthenticationPrincipal Jwt jwt) {
        return admin.changeStatus(id, body.active(), UUID.fromString(jwt.getSubject()));
    }

    @PutMapping("/{id}/roles")
    public UserResponse roles(@PathVariable UUID id, @Valid @RequestBody RolesRequest body,
                              @AuthenticationPrincipal Jwt jwt) {
        return admin.changeRoles(id, body.roles(), UUID.fromString(jwt.getSubject()));
    }
}
