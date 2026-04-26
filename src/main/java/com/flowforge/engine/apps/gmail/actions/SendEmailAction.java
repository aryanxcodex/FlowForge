package com.flowforge.engine.apps.gmail.actions;

import com.flowforge.engine.apps.gmail.common.GmailApiClient;
import com.flowforge.engine.context.WorkflowContext;
import com.flowforge.engine.integration.ActionCommand;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SendEmailAction implements ActionCommand {

    private final GmailApiClient gmailApiClient;

    public SendEmailAction(GmailApiClient gmailApiClient) {
        this.gmailApiClient = gmailApiClient;
    }

    @Override
    public String getKey() {
        return "sendEmail";
    }

    @Override
    public String getName() {
        return "Send Email";
    }

    @Override
    public void run(WorkflowContext context) {
        Map<String, Object> params = context.getParameters();
        String to = getAsString(params, "to", "unknown@example.com");
        String subject = getAsString(params, "subject", "No Subject");
        String body = getAsString(params, "body", "");

        String messageId = gmailApiClient.sendEmail(to, subject, body);
        context.setActionOutput(Map.of(
                "messageId", messageId,
                "to", to,
                "subject", subject,
                "status", "queued"
        ));
    }

    private String getAsString(Map<String, Object> params, String key, String defaultValue) {
        Object value = params.get(key);
        return value == null ? defaultValue : value.toString();
    }
}
