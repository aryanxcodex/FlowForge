package com.flowforge.engine.context;

import com.flowforge.model.Connection;
import com.flowforge.model.Execution;
import com.flowforge.model.Step;

import lombok.Builder;
import lombok.Data;
import java.util.Map;

@Data
@Builder
public class WorkflowContext {
    private final Execution execution;
    private final Step currentStep;
    private final Connection connection;
    
    // Fully resolved configuration parameters for this step's execution
    private final Map<String, Object> parameters;
    
    private Object actionOutput;

    public void setActionOutput(Object output) {
        this.actionOutput = output;
    }
}
