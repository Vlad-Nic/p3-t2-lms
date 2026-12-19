package com.syskan.lms.identity.application;

// Login answer. The refresh token is added in PR 4.
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
