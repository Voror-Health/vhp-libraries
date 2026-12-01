package org.voror.common.auth;

public record OAuthToken(
    String accessToken,
    String refreshToken,
    int expiresIn,
    String tokenType
) {}
