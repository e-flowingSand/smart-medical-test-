package com.smarthealth.common;

import com.smarthealth.model.Role;
import com.smarthealth.service.AuditLogService;
import com.smarthealth.service.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthContextInterceptor implements HandlerInterceptor {

    public static final String ATTR_PRINCIPAL = "AUTH_PRINCIPAL";

    private final JwtService jwtService;
    private final AuditLogService auditLogService;

    public AuthContextInterceptor(JwtService jwtService, AuditLogService auditLogService) {
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if (path.equals("/api/health")
                || path.equals("/api/auth/sms-code")
                || path.equals("/api/auth/patient-login")
                || path.equals("/api/auth/staff-login")
                || path.equals("/api/drugs")) {
            return true;
        }
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "缺少认证令牌，请先登录");
        }
        JwtService.AuthPrincipal principal = jwtService.parseToken(authHeader.substring(7));
        checkRoleAccess(path, principal);
        request.setAttribute(ATTR_PRINCIPAL, principal);
        return true;
    }

    private void checkRoleAccess(String path, JwtService.AuthPrincipal principal) {
        Role role = principal.role();
        if (path.startsWith("/api/admin/") && role != Role.ADMIN) {
            auditLogService.record(principal.userId(), role.name(), "UNAUTHORIZED_ACCESS", "ADMIN_API", path,
                    "越权访问管理后台接口被拦截", "DENIED");
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无管理后台访问权限");
        }
        if (path.startsWith("/api/doctor/") && role != Role.DOCTOR) {
            auditLogService.record(principal.userId(), role.name(), "UNAUTHORIZED_ACCESS", "DOCTOR_API", path,
                    "越权访问医生端接口被拦截", "DENIED");
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅执业医生可访问该接口");
        }
        if (path.startsWith("/api/pharmacy/prescriptions/") && role != Role.PHARMACIST) {
            auditLogService.record(principal.userId(), role.name(), "UNAUTHORIZED_ACCESS", "PHARMACIST_API", path,
                    "非执业药师尝试审方被拦截", "DENIED");
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅执业药师可执行处方审核");
        }
        if (path.startsWith("/api/pharmacy/") && role != Role.PHARMACIST && role != Role.PHARMACY_STAFF) {
            auditLogService.record(principal.userId(), role.name(), "UNAUTHORIZED_ACCESS", "PHARMACY_API", path,
                    "越权访问药店端接口被拦截", "DENIED");
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无药店端访问权限");
        }
        if (path.startsWith("/api/compliance/") && role != Role.DOCTOR && role != Role.PHARMACIST) {
            auditLogService.record(principal.userId(), role.name(), "UNAUTHORIZED_ACCESS", "COMPLIANCE_API", path,
                    "越权访问处方合规审查接口被拦截", "DENIED");
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅医生与执业药师可触发处方合规审查");
        }
    }
}
