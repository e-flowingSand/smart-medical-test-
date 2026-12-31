package com.smarthealth.handler;

import com.smarthealth.common.ApiResponse;
import com.smarthealth.common.AuthContextInterceptor;
import com.smarthealth.service.AuthService;
import com.smarthealth.service.JwtService;
import com.smarthealth.service.WhitelistService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthHandler {

    private final AuthService authService;
    private final WhitelistService whitelistService;

    public AuthHandler(AuthService authService, WhitelistService whitelistService) {
        this.authService = authService;
        this.whitelistService = whitelistService;
    }

    @PostMapping("/sms-code")
    public ApiResponse<Map<String, Object>> sendSmsCode(@RequestBody Map<String, String> body) {
        return ApiResponse.ok(authService.sendSmsCode(body.get("phone")));
    }

    @PostMapping("/patient-login")
    public ApiResponse<Map<String, Object>> patientLogin(@RequestBody Map<String, String> body) {
        return ApiResponse.ok(authService.patientLogin(body.get("phone"), body.get("code")));
    }

    @PostMapping("/staff-login")
    public ApiResponse<Map<String, Object>> staffLogin(@RequestBody Map<String, String> body) {
        return ApiResponse.ok(authService.staffLogin(body.get("username"), body.get("password")));
    }

    @PostMapping("/verify-realname")
    public ApiResponse<Map<String, Object>> verifyRealName(HttpServletRequest req, @RequestBody Map<String, String> body) {
        JwtService.AuthPrincipal p = (JwtService.AuthPrincipal) req.getAttribute(AuthContextInterceptor.ATTR_PRINCIPAL);
        return ApiResponse.ok(whitelistService.verifyPatientRealName(p.userId(), body.get("realName"), body.get("idCard")));
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me(HttpServletRequest req) {
        JwtService.AuthPrincipal p = (JwtService.AuthPrincipal) req.getAttribute(AuthContextInterceptor.ATTR_PRINCIPAL);
        return ApiResponse.ok(authService.getMaskedProfile(p.userId()));
    }
}
