package org.voror.auth;

public record TokenResponse(
    String sessionId,
    UserInfo user
) {}
