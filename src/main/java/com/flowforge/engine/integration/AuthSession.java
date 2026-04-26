package com.flowforge.engine.integration;

import java.time.Instant;
import java.util.Map;

public record AuthSession(
        Map<String, Object> authData,
        Instant expiresAt
) {
}
