package org.voror.common.auth;

import java.util.List;

public record UserInfo(
    String id,
    String username,
    String displayName,
    String email,
    List<String> roles,
    List<String> groups
) {}
