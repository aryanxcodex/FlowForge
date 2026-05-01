package com.flowforge.engine.apps.gmail.auth;

import com.flowforge.engine.integration.AppAuthProvider;
import com.flowforge.engine.integration.AuthSession;
import com.flowforge.model.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class GmailOAuthAuthProvider implements AppAuthProvider {

    @Override
    public String getType() {
        return "oauth2";
    }

    @Override
    public AuthSession refreshIfNeeded(Connection connection) {
        // Placeholder strategy: return current encrypted payload and mark it valid for one hour.
        // Replace with real refresh token flow against Google OAuth token endpoint.
        Map<String, Object> authData = new LinkedHashMap<>();
        authData.put("connectionKey", connection.getKey());
        authData.put("rawData", connection.getData());
        authData.put("rawRefreshData", connection.getRefreshData());

        return new AuthSession(authData, Instant.now().plusSeconds(3600));
    }
}
