package com.flowforge.engine.apps.gmail.common;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class GmailApiClient {

    public String sendEmail(String to, String subject, String body) {
        // Placeholder call for now. Replace with actual Gmail API client integration.
        return "mock-message-id-" + Math.abs((to + subject).hashCode());
    }

    public List<Map<String, Object>> fetchNewMessages(int limit) {
        // Placeholder polling result. Replace with incremental fetch using historyId/pageToken.
        return List.of(
                Map.of("id", "mail-1001", "subject", "Welcome to FlowForge", "from", "noreply@example.com")
        );
    }

    public List<Map<String, String>> fetchLabels() {
        return List.of(
                Map.of("id", "INBOX", "name", "Inbox"),
                Map.of("id", "SENT", "name", "Sent"),
                Map.of("id", "IMPORTANT", "name", "Important")
        );
    }
}
