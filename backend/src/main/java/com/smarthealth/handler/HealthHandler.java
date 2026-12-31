package com.smarthealth.handler;

import com.smarthealth.common.ApiResponse;
import com.smarthealth.model.Drug;
import com.smarthealth.model.repo.DrugRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthHandler {

    private final DataSource dataSource;
    private final DrugRepository drugRepository;

    public HealthHandler(DataSource dataSource, DrugRepository drugRepository) {
        this.dataSource = dataSource;
        this.drugRepository = drugRepository;
    }

    @GetMapping("/health")
    public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("service", "smart-health-platform");
        status.put("timestamp", Instant.now().toString());
        try (Connection conn = dataSource.getConnection()) {
            boolean valid = conn.isValid(2);
            status.put("status", valid ? "UP" : "DOWN");
            status.put("database", valid ? "UP" : "DOWN");
            return valid
                    ? ResponseEntity.ok(ApiResponse.ok(status))
                    : ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ApiResponse<>(503, "DB不可用", status));
        } catch (Exception e) {
            status.put("status", "DOWN");
            status.put("database", "DOWN");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ApiResponse<>(503, "数据库连接失败", status));
        }
    }

    @GetMapping("/drugs")
    public ApiResponse<List<Drug>> listDrugs() {
        return ApiResponse.ok(drugRepository.findAll());
    }
}
