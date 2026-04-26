package com.flowforge.engine.integration;

import java.util.List;
import java.util.Optional;

public interface AppIntegration {
    /**
     * Unique identifier for the app, e.g., 'slack', 'gmail', 'logger'
     */
    String getAppKey();

    /**
     * Human-readable name
     */
    String getName();

    /**
     * Actions this app supports
     */
    List<ActionCommand> getActions();

    /**
     * Triggers this app supports
     */
    List<TriggerCommand> getTriggers();

    /**
     * Authentication strategy for this app (OAuth2, API key, etc.).
     */
    default Optional<AppAuthProvider> getAuthProvider() {
        return Optional.empty();
    }

    /**
     * Optional providers that return runtime options for dynamic fields.
     */
    default List<DynamicDataProvider> getDynamicDataProviders() {
        return List.of();
    }
}
