package com.flowforge.engine.integration;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/integrations")
public class IntegrationSandboxController {

    private final AppIntegrationRegistry appRegistry;
    private final IntegrationExecutionService executionService;

    public IntegrationSandboxController(AppIntegrationRegistry appRegistry, IntegrationExecutionService executionService) {
        this.appRegistry = appRegistry;
        this.executionService = executionService;
    }

    @GetMapping
    public List<Map<String, Object>> listApps() {
        return appRegistry.getAll().stream().map(app -> Map.of(
                "appKey", app.getAppKey(),
                "name", app.getName(),
                "authType", app.getAuthProvider().map(AppAuthProvider::getType).orElse("none"),
                "actions", app.getActions().stream().map(ActionCommand::getKey).toList(),
                "triggers", app.getTriggers().stream().map(TriggerCommand::getKey).toList(),
                "dynamicData", app.getDynamicDataProviders().stream().map(DynamicDataProvider::getKey).toList()
        )).toList();
    }

    @PostMapping("/{appKey}/actions/{actionKey}/run")
    public ResponseEntity<Map<String, Object>> runAction(
            @PathVariable String appKey,
            @PathVariable String actionKey,
            @RequestBody(required = false) Map<String, Object> parameters
    ) throws Exception {
        Object result = executionService.executeAction(appKey, actionKey, parameters);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("result", result);
        return ResponseEntity.ok(payload);
    }

    @PostMapping("/{appKey}/triggers/{triggerKey}/run")
    public ResponseEntity<Map<String, Object>> runTrigger(
            @PathVariable String appKey,
            @PathVariable String triggerKey,
            @RequestBody(required = false) Map<String, Object> parameters
    ) throws Exception {
        Object result = executionService.runTrigger(appKey, triggerKey, parameters);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("result", result);
        return ResponseEntity.ok(payload);
    }
}
