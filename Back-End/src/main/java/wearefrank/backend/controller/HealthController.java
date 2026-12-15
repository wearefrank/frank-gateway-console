package wearefrank.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import wearefrank.backend.dto.YamlApisixConfig;
import wearefrank.backend.service.ApisixClient;
import wearefrank.backend.service.LokiClient;
import wearefrank.backend.service.YamlStoreService;

import java.util.Map;

// Public liveness checks for the console's dependencies, kept out of /actuator/health so a down dependency never marks the console itself down.
@RestController
public class HealthController {

    private static final String UP = "UP";
    private static final String DOWN = "DOWN";

    private final YamlStoreService yamlStoreService;
    private final ApisixClient apisixClient;
    private final LokiClient lokiClient;

    public HealthController(YamlStoreService yamlStoreService, ApisixClient apisixClient, LokiClient lokiClient) {
        this.yamlStoreService = yamlStoreService;
        this.apisixClient = apisixClient;
        this.lokiClient = lokiClient;
    }

    @GetMapping("/api/health/apisix")
    public ResponseEntity<Map<String, String>> apisixHealth() {
        boolean apisixUp = isApisixUp();
        return statusResponse(apisixUp, Map.of("status", status(apisixUp)));
    }

    @GetMapping("/api/health/loki")
    public ResponseEntity<Map<String, String>> lokiHealth() {
        boolean lokiUp = lokiClient.isReady();
        return statusResponse(lokiUp, Map.of("status", status(lokiUp)));
    }

    @GetMapping("/api/health")
    public ResponseEntity<Map<String, String>> allHealth() {
        boolean apisixUp = isApisixUp();
        boolean lokiUp = lokiClient.isReady();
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
