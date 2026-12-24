package com.syskan.lms.identity.application;

// Login answer: the access token plus the user it belongs to, so the frontend can show the
// name and roles straight away (same fields as GET /users/me). The refresh token is added in PR 4.
public record TokenResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
}
