package com.flowforge.engine.integration;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowforge.engine.context.WorkflowContext;
import com.flowforge.model.Action;
import com.flowforge.model.Execution;
import com.flowforge.model.Step;
import com.flowforge.model.Trigger;
import java.util.Collections;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class IntegrationExecutionService {

    private final AppIntegrationRegistry appRegistry;
    private final ObjectMapper objectMapper;

    public IntegrationExecutionService(AppIntegrationRegistry appRegistry, ObjectMapper objectMapper) {
        this.appRegistry = appRegistry;
        this.objectMapper = objectMapper;
    }

    public Object executeAction(Execution execution, Action action) throws Exception {
        WorkflowContext context = buildContext(execution, action);
        ActionCommand command = appRegistry.getRequiredAction(action.getAppKey(), action.getKey());
        command.run(context);
        return context.getActionOutput();
    }

    public Object executeAction(String appKey, String actionKey, Map<String, Object> parameters) throws Exception {
        WorkflowContext context = WorkflowContext.builder()
                .execution(null)
                .currentStep(null)
                .connection(null)
                .parameters(parameters == null ? Collections.emptyMap() : parameters)
                .build();

        ActionCommand command = appRegistry.getRequiredAction(appKey, actionKey);
        command.run(context);
        return context.getActionOutput();
    }

    public Object runTrigger(Execution execution, Trigger trigger) throws Exception {
        WorkflowContext context = buildContext(execution, trigger);
        TriggerCommand command = appRegistry.getRequiredTrigger(trigger.getAppKey(), trigger.getKey());
        command.run(context);
        return context.getActionOutput();
    }

    public Object runTrigger(String appKey, String triggerKey, Map<String, Object> parameters) throws Exception {
        WorkflowContext context = WorkflowContext.builder()
                .execution(null)
                .currentStep(null)
                .connection(null)
                .parameters(parameters == null ? Collections.emptyMap() : parameters)
                .build();

        TriggerCommand command = appRegistry.getRequiredTrigger(appKey, triggerKey);
        command.run(context);
        return context.getActionOutput();
    }

    public AuthSession resolveAuthSession(Step step) {
        if (step.getConnection() == null) {
            return null;
        }

        AppIntegration integration = appRegistry.getRequired(step.getAppKey());
        return integration.getAuthProvider()
                .map(provider -> provider.refreshIfNeeded(step.getConnection()))
                .orElse(null);
    }

    private WorkflowContext buildContext(Execution execution, Step step) {
        return WorkflowContext.builder()
                .execution(execution)
                .currentStep(step)
                .connection(step.getConnection())
                .parameters(parseParameters(step.getParameters()))
                .build();
    }

    private Map<String, Object> parseParameters(String rawParameters) {
        if (rawParameters == null || rawParameters.isBlank()) {
            return Collections.emptyMap();
        }

        try {
            return objectMapper.readValue(rawParameters, new TypeReference<>() {});
        } catch (Exception ex) {
            throw new IllegalArgumentException("Step parameters must be valid JSON object", ex);
        }
    }
}
