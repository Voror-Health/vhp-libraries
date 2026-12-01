package org.voror.auth;

public record AuthConfig(
    String gatewayHost,
    String application,
    String clientId,
    String clientSecret,
    int sessionTtlMinutes,
    String truststorePath,
    String truststorePassword,
    RetryPolicy retryPolicy
) {
    public AuthConfig(String gatewayHost, String application, String clientId,
                       String clientSecret) {
        this(gatewayHost, application, clientId, clientSecret,
              1440, "", "", RetryPolicy.defaults());
    }
}
