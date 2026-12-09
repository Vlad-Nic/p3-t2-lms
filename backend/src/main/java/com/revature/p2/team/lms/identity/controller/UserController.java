package com.revature.p2.team.lms.identity.controller;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.identity.dto.UserResponse;
import com.revature.p2.team.lms.identity.dto.UserSummary;
import com.revature.p2.team.lms.identity.service.IdentityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Signed-in user's own profile")
public class UserController {

    private final CurrentUser currentUser;
    private final IdentityService identityService;

    public UserController(CurrentUser currentUser, IdentityService identityService) {
        this.currentUser = currentUser;
        this.identityService = identityService;
    }

    @GetMapping("/me")
    @Operation(summary = "Profile of the user who owns the token")
    public UserResponse me() {
        UserSummary summary = identityService.findUserById(currentUser.id())
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (!summary.active()) {
            // Token is still valid but the account was deactivated since login.
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE", "This account has been deactivated");
        }
        return UserResponse.from(summary);
    }
}
