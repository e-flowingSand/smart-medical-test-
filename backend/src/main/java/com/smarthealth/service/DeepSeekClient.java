package com.smarthealth.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class DeepSeekClient {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekClient.class);

    private final String apiKey;
    private final String endpointUrl;
    private final String model;
    private final int timeoutSeconds;
    private final ObjectMapper objectMapper;
    private final PrivacyCryptoService cryptoService;
    private final HttpClient httpClient;

    public DeepSeekClient(@Value("${app.deepseek.api-key:}") String apiKey,
                          @Value("${app.deepseek.base-url:https://api.deepseek.com/v1}") String baseUrl,
                          @Value("${app.deepseek.model:deepseek-chat}") String model,
                          @Value("${app.deepseek.timeout-seconds:30}") int timeoutSeconds,
                          ObjectMapper objectMapper,
                          PrivacyCryptoService cryptoService) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        String trimmedUrl = (baseUrl == null || baseUrl.isBlank())
                ? "https://api.deepseek.com/v1"
                : baseUrl.trim().replaceAll("/+$", "");
        this.endpointUrl = trimmedUrl.endsWith("/chat/completions")
                ? trimmedUrl
                : trimmedUrl + "/chat/completions";
        this.model = (model == null || model.isBlank()) ? "deepseek-chat" : model.trim();
        this.timeoutSeconds = Math.max(2, timeoutSeconds);
        this.objectMapper = objectMapper;
        this.cryptoService = cryptoService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.min(10, this.timeoutSeconds)))
                .build();
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && !apiKey.startsWith("CHANGE_ME");
    }

    public String getModelName() {
        return isConfigured() ? model : "rule-fallback";
    }

    public Optional<String> chat(String systemPrompt, String userPrompt) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        try {
            String safeUserPrompt = cryptoService.scrubFreeText(userPrompt);
            Map<String, Object> body = Map.of(
                    "model", model,
                    "temperature", 0.2,
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", safeUserPrompt)
                    )
            );
            String jsonBody = objectMapper.writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpointUrl))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                JsonNode root = objectMapper.readTree(response.body());
                JsonNode messageNode = root.path("choices").path(0).path("message");
                String content = messageNode.path("content").asText("").trim();
                if (!content.isBlank()) {
                    return Optional.of(content);
                }
                log.warn("DeepSeek API 返回 200 但 choices[0].message.content 为空，model={}", model);
            } else {
                log.warn("DeepSeek API 调用返回非 2xx 状态码: status={}, model={}, endpoint={}",
                        response.statusCode(), model, endpointUrl);
            }
            return Optional.empty();
        } catch (Exception e) {
            log.warn("DeepSeek API 调用异常，已降级为本地规则输出: type={}, msg={}",
                    e.getClass().getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }
}
