package com.revature.p2.team.lms.identity.controller;

import com.revature.p2.team.lms.identity.dto.AdminUserPage;
import com.revature.p2.team.lms.identity.dto.AdminUserResponse;
import com.revature.p2.team.lms.identity.dto.UpdateUserRolesRequest;
import com.revature.p2.team.lms.identity.dto.UpdateUserStatusRequest;
import com.revature.p2.team.lms.identity.service.UserAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only user management. Every endpoint here returns 403 for non-admins. */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin users", description = "List users, activate/deactivate accounts and change roles (ADMIN)")
public class AdminUserController {

    private final UserAdminService userAdminService;

    public AdminUserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    @Operation(summary = "Page of users; search matches email, first or last name")
    public AdminUserPage listUsers(@RequestParam(required = false) String search,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return userAdminService.listUsers(search, page, size);
    }

    @GetMapping("/{userId}")
    @Operation(summary = "One user with roles and status")
    public AdminUserResponse getUser(@PathVariable Long userId) {
        return userAdminService.getUser(userId);
    }

    @PatchMapping("/{userId}/status")
    @Operation(summary = "Activate or deactivate an account (soft delete)")
    public AdminUserResponse updateStatus(@PathVariable Long userId,
                                          @Valid @RequestBody UpdateUserStatusRequest request) {
        return userAdminService.updateStatus(userId, request.active());
    }

    @PutMapping("/{userId}/roles")
    @Operation(summary = "Replace the user's roles with the given set")
    public AdminUserResponse updateRoles(@PathVariable Long userId,
                                         @Valid @RequestBody UpdateUserRolesRequest request) {
        return userAdminService.updateRoles(userId, request.roles());
    }
}
