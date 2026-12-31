package com.smarthealth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smarthealth.common.BusinessException;
import com.smarthealth.model.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class JwtService {

    public record AuthPrincipal(Long userId, Role role, boolean verified) {}

    private final PrivacyCryptoService cryptoService;
    private final ObjectMapper objectMapper;
    private final String jwtSecret;
    private final long expireHours;

    public JwtService(PrivacyCryptoService cryptoService,
                      ObjectMapper objectMapper,
                      @Value("${app.security.jwt-secret:}") String jwtSecret,
                      @Value("${app.security.token-expire-hours:24}") long expireHours) {
        this.cryptoService = cryptoService;
        this.objectMapper = objectMapper;
        this.jwtSecret = (jwtSecret == null || jwtSecret.isBlank())
                ? "LocalDevJwtFallbackSecret_SetEnvInProd_32B"
                : jwtSecret;
        this.expireHours = expireHours;
    }

    public String generateToken(Long userId, Role role, boolean verified) {
        try {
            String headerJson = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", userId);
            payload.put("role", role.name());
            payload.put("verified", verified);
            payload.put("exp", Instant.now().plusSeconds(expireHours * 3600).getEpochSecond());

            String headerB64 = base64Url(headerJson.getBytes(StandardCharsets.UTF_8));
            String payloadB64 = base64Url(objectMapper.writeValueAsBytes(payload));
            String signingInput = headerB64 + "." + payloadB64;
            String sig = cryptoService.hmacSha256Hex(signingInput, jwtSecret);
            return signingInput + "." + sig;
        } catch (Exception e) {
            throw new IllegalStateException("JWT 生成失败", e);
        }
    }

    @SuppressWarnings("unchecked")
    public AuthPrincipal parseToken(String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "MISSING_TOKEN", "请先登录");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "令牌格式非法");
        }
        String expectedSig = cryptoService.hmacSha256Hex(parts[0] + "." + parts[1], jwtSecret);
        if (!expectedSig.equals(parts[2])) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "令牌签名无效");
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(decoded, Map.class);
            long exp = ((Number) claims.get("exp")).longValue();
            if (Instant.now().getEpochSecond() > exp) {
                throw new BusinessException(HttpStatus.UNAUTHORIZED, "TOKEN_EXPIRED", "登录已过期，请重新登录");
            }
            Long userId = ((Number) claims.get("sub")).longValue();
            Role role = Role.valueOf(String.valueOf(claims.get("role")));
            boolean verified = Boolean.TRUE.equals(claims.get("verified"));
            return new AuthPrincipal(userId, role, verified);
        } catch (BusinessException be) {
            throw be;
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "令牌解析失败");
        }
    }

    private String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
