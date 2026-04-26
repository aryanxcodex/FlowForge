package com.flowforge.engine.integration;

import jakarta.annotation.PostConstruct;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class AppIntegrationRegistry {

    private final List<AppIntegration> appIntegrations;
    private final Map<String, AppIntegration> byAppKey = new LinkedHashMap<>();

    public AppIntegrationRegistry(List<AppIntegration> appIntegrations) {
        this.appIntegrations = appIntegrations;
    }

    @PostConstruct
    void initialize() {
        for (AppIntegration integration : appIntegrations) {
            AppIntegration previous = byAppKey.putIfAbsent(integration.getAppKey(), integration);
            if (previous != null) {
                throw new IllegalStateException("Duplicate app integration key detected: " + integration.getAppKey());
            }
        }
    }

    public List<AppIntegration> getAll() {
        return appIntegrations;
    }

    public AppIntegration getRequired(String appKey) {
        AppIntegration integration = byAppKey.get(appKey);
        if (integration == null) {
            throw new IllegalArgumentException("No app integration registered for appKey=" + appKey);
        }
        return integration;
    }

    public ActionCommand getRequiredAction(String appKey, String actionKey) {
        return getRequired(appKey).getActions().stream()
                .filter(action -> action.getKey().equals(actionKey))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No action registered for appKey=" + appKey + " and key=" + actionKey));
    }

    public TriggerCommand getRequiredTrigger(String appKey, String triggerKey) {
        return getRequired(appKey).getTriggers().stream()
                .filter(trigger -> trigger.getKey().equals(triggerKey))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No trigger registered for appKey=" + appKey + " and key=" + triggerKey));
    }

    public Optional<DynamicDataProvider> findDynamicDataProvider(String appKey, String providerKey) {
        return getRequired(appKey).getDynamicDataProviders().stream()
                .filter(provider -> provider.getKey().equals(providerKey))
                .findFirst();
    }
}
