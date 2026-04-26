package com.flowforge.engine.integration;

import com.flowforge.engine.context.WorkflowContext;
import java.util.List;

public interface DynamicDataProvider {
    String getKey();
    String getName();
    List<FieldOption> resolveOptions(WorkflowContext context) throws Exception;
}
