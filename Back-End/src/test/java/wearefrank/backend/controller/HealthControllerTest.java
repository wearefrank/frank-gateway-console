package wearefrank.backend.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import wearefrank.backend.dto.YamlApisixConfig;
import wearefrank.backend.service.ApisixClient;
import wearefrank.backend.service.LogsService;
import wearefrank.backend.service.YamlStoreService;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
class HealthControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    YamlStoreService yamlStoreService;

    @MockitoBean
    ApisixClient apisixClient;

    @MockitoBean
    LogsService logsService;

    @BeforeEach
    void setUp() {
        when(yamlStoreService.getConfig()).thenReturn(new YamlApisixConfig("http://127.0.0.1", 9882, 9881));
    }

    private void lokiQueryFails() {
        when(logsService.getRecentLogs(null, null, null, 0L, null, 1)).thenThrow(new RuntimeException("Loki returned 404"));
    }

    @Test
    void lokiHealth_returns200_whenLogQuerySucceeds() throws Exception {
        when(logsService.getRecentLogs(null, null, null, 0L, null, 1)).thenReturn(List.of());

        mockMvc.perform(get("/api/health/loki"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void lokiHealth_returns503_whenLogQueryFails() throws Exception {
        lokiQueryFails();

        mockMvc.perform(get("/api/health/loki"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"));
    }

    @Test
    void allHealth_returns200_whenEverythingUp() throws Exception {
        when(apisixClient.checkControl("http://127.0.0.1", 9882)).thenReturn(true);
        when(logsService.getRecentLogs(null, null, null, 0L, null, 1)).thenReturn(List.of());

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.apisix").value("UP"))
                .andExpect(jsonPath("$.loki").value("UP"));
    }

    @Test
    void allHealth_returns503_whenOneComponentDown() throws Exception {
        when(apisixClient.checkControl("http://127.0.0.1", 9882)).thenReturn(true);
        lokiQueryFails();

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.apisix").value("UP"))
                .andExpect(jsonPath("$.loki").value("DOWN"));
    }
}
