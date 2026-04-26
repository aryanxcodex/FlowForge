package com.flowforge.engine.apps.gmail.dynamicdata;

import com.flowforge.engine.apps.gmail.common.GmailApiClient;
import com.flowforge.engine.context.WorkflowContext;
import com.flowforge.engine.integration.DynamicDataProvider;
import com.flowforge.engine.integration.FieldOption;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class GmailLabelsDynamicDataProvider implements DynamicDataProvider {

    private final GmailApiClient gmailApiClient;

    public GmailLabelsDynamicDataProvider(GmailApiClient gmailApiClient) {
        this.gmailApiClient = gmailApiClient;
    }

    @Override
    public String getKey() {
        return "gmail.labels";
    }

    @Override
    public String getName() {
        return "Gmail Labels";
    }

    @Override
    public List<FieldOption> resolveOptions(WorkflowContext context) {
        return gmailApiClient.fetchLabels().stream()
                .map(label -> new FieldOption(label.get("id"), label.get("name")))
                .toList();
    }
}
