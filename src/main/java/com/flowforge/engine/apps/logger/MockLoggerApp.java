package com.flowforge.engine.apps.logger;

import com.flowforge.engine.integration.ActionCommand;
import com.flowforge.engine.integration.AppIntegration;
import com.flowforge.engine.integration.TriggerCommand;
import com.flowforge.engine.context.WorkflowContext;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MockLoggerApp implements AppIntegration {

    @Override
    public String getAppKey() {
        return "logger";
    }

    @Override
    public String getName() {
        return "Console Logger";
    }

    @Override
    public List<ActionCommand> getActions() {
        return List.of(new ActionCommand() {
            @Override
            public String getKey() {
                return "logMessage";
            }

            @Override
            public String getName() {
                return "Log a Message";
            }

            @Override
            public void run(WorkflowContext context) {
                Object rawMessage = context.getParameters().get("message");
                String message = rawMessage != null ? rawMessage.toString() : "null";
                
                System.out.println("[MockLoggerApp] -> Executing logMessage: >>> " + message + " <<<");
                
                // Store output so the engine can save it to ExecutionStep
                context.setActionOutput("Message successfully printed to console.");
            }
        });
    }

    @Override
    public List<TriggerCommand> getTriggers() {
        return List.of(); // Logger has no triggers
    }
}
