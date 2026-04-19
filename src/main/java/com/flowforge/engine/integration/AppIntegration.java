package com.flowforge.engine.integration;

import java.util.List;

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
}
