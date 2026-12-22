package wearefrank.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import wearefrank.backend.dto.YamlApisixConfig;
import wearefrank.backend.service.ApisixClient;
import wearefrank.backend.service.LogsService;
import wearefrank.backend.service.YamlStoreService;

import java.util.Map;

// Public liveness checks for the console's dependencies, kept out of /actuator/health so a down dependency never marks the console itself down.
@RestController
public class HealthController {

    private static final String UP = "UP";
    private static final String DOWN = "DOWN";

    private final YamlStoreService yamlStoreService;
    private final ApisixClient apisixClient;
    private final LogsService logsService;

    public HealthController(YamlStoreService yamlStoreService, ApisixClient apisixClient, LogsService logsService) {
        this.yamlStoreService = yamlStoreService;
        this.apisixClient = apisixClient;
        this.logsService = logsService;
    }

    @GetMapping("/api/health/apisix")
    public ResponseEntity<Map<String, String>> apisixHealth() {
        boolean apisixUp = isApisixUp();
        return statusResponse(apisixUp, Map.of("status", status(apisixUp)));
    }

    @GetMapping("/api/health/loki")
    public ResponseEntity<Map<String, String>> lokiHealth() {
        boolean lokiUp = isLokiUp();
        return statusResponse(lokiUp, Map.of("status", status(lokiUp)));
    }

    @GetMapping("/api/health")
    public ResponseEntity<Map<String, String>> allHealth() {
        boolean apisixUp = isApisixUp();
        boolean lokiUp = isLokiUp();
        boolean allUp = apisixUp && lokiUp;
        Map<String, String> body = Map.of(
                "status", status(allUp),
                "apisix", status(apisixUp),
                "loki", status(lokiUp));
        return statusResponse(allUp, body);
    }

    private boolean isApisixUp() {
        YamlApisixConfig config = yamlStoreService.getConfig();
        return apisixClient.checkControl(config.host(), config.controlPort());
    }

    // Same probe as the dashboard's Loki status: one real log query, so it is DOWN only when the log panels would fail.
    private boolean isLokiUp() {
        try {
            logsService.getRecentLogs(null, null, null, 0L, null, 1);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String status(boolean up) {
        if (up) {
            return UP;
        }
        return DOWN;
    }

    private static ResponseEntity<Map<String, String>> statusResponse(boolean up, Map<String, String> body) {
        if (up) {
            return ResponseEntity.ok(body);
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
