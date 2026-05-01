package com.flowforge.engine.apps.gmail;

import com.flowforge.engine.apps.gmail.auth.GmailOAuthAuthProvider;
import com.flowforge.engine.apps.gmail.dynamicdata.GmailLabelsDynamicDataProvider;
import com.flowforge.engine.integration.ActionCommand;
import com.flowforge.engine.integration.AppAuthProvider;
import com.flowforge.engine.integration.AppIntegration;
import com.flowforge.engine.integration.DynamicDataProvider;
import com.flowforge.engine.integration.TriggerCommand;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class GmailAppIntegration implements AppIntegration {

    private final GmailOAuthAuthProvider authProvider;
    private final List<ActionCommand> actions;
    private final List<TriggerCommand> triggers;
    private final List<DynamicDataProvider> dynamicDataProviders;

    public GmailAppIntegration(
            GmailOAuthAuthProvider authProvider,
            List<ActionCommand> allActions,
            List<TriggerCommand> allTriggers,
            GmailLabelsDynamicDataProvider labelsProvider
    ) {
        this.authProvider = authProvider;
        this.actions = allActions.stream()
                .filter(action -> action.getClass().getPackageName().contains(".engine.apps.gmail.actions"))
                .toList();
        this.triggers = allTriggers.stream()
                .filter(trigger -> trigger.getClass().getPackageName().contains(".engine.apps.gmail.triggers"))
                .toList();
        this.dynamicDataProviders = List.of(labelsProvider);
    }

    @Override
    public String getAppKey() {
        return "gmail";
    }

    @Override
    public String getName() {
        return "Gmail";
    }

    @Override
    public List<ActionCommand> getActions() {
        return actions;
    }

    @Override
    public List<TriggerCommand> getTriggers() {
        return triggers;
    }

    @Override
    public Optional<AppAuthProvider> getAuthProvider() {
        return Optional.of(authProvider);
    }

    @Override
    public List<DynamicDataProvider> getDynamicDataProviders() {
        return dynamicDataProviders;
    }
}
