package org.voror.common.auth;

public record CasdoorAuthConfig(
    String casdoorEndpoint,
    String orgName,
    String appName,
    String clientId,
    String clientSecret,
    String username,
    String password,
    String truststorePath,
    String truststorePassword,
    RetryPolicy retryPolicy
) {
    public CasdoorAuthConfig(String casdoorEndpoint, String orgName, String appName,
                               String clientId, String clientSecret) {
        this(casdoorEndpoint, orgName, appName, clientId, clientSecret,
              "", "", "", "", RetryPolicy.defaults());
    }

    public boolean usePasswordGrant() {
        return !username.isEmpty() && !password.isEmpty();
    }
}
