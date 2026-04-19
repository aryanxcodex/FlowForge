package com.flowforge.engine.integration;

import com.flowforge.engine.context.WorkflowContext;

public interface TriggerCommand {
    String getKey();
    String getName();
    String getType(); // e.g. "polling", "webhook"
    
    // For registering/unregistering Webhooks with the 3rd party service
    default void registerHook(WorkflowContext context) throws Exception {}
    default void unregisterHook(WorkflowContext context) throws Exception {}
    
    // For polling or direct validation
    void run(WorkflowContext context) throws Exception;
}
