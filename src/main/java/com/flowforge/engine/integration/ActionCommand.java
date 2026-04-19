package com.flowforge.engine.integration;

import com.flowforge.engine.context.WorkflowContext;

public interface ActionCommand {
    String getKey();
    String getName();
    void run(WorkflowContext context) throws Exception;
}
