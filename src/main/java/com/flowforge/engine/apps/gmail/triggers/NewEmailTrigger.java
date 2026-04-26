package com.flowforge.engine.apps.gmail.triggers;

import com.flowforge.engine.apps.gmail.common.GmailApiClient;
import com.flowforge.engine.context.WorkflowContext;
import com.flowforge.engine.integration.TriggerCommand;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class NewEmailTrigger implements TriggerCommand {

    private final GmailApiClient gmailApiClient;

    public NewEmailTrigger(GmailApiClient gmailApiClient) {
        this.gmailApiClient = gmailApiClient;
    }

    @Override
    public String getKey() {
        return "newEmail";
    }

    @Override
    public String getName() {
        return "New Email";
    }

    @Override
    public String getType() {
        return "polling";
    }

    @Override
    public void run(WorkflowContext context) {
        int limit = 10;
        Object rawLimit = context.getParameters().get("limit");
        if (rawLimit instanceof Number number) {
            limit = number.intValue();
        }

        List<Map<String, Object>> emails = gmailApiClient.fetchNewMessages(limit);
        context.setActionOutput(Map.of(
                "trigger", "newEmail",
                "count", emails.size(),
                "events", emails
        ));
    }
}
