package com.flowforge.engine.integration;

import com.flowforge.model.Connection;

public interface AppAuthProvider {
    String getType();

    /**
     * Refreshes credentials when required and returns effective auth data.
     */
    AuthSession refreshIfNeeded(Connection connection);
}
