package com.smarthealth.handler;

import com.smarthealth.common.ApiResponse;
import com.smarthealth.common.AuthContextInterceptor;
import com.smarthealth.model.Appointment;
import com.smarthealth.model.AuditLog;
import com.smarthealth.model.Role;
import com.smarthealth.model.WhitelistEntry;
import com.smarthealth.service.AppointmentService;
import com.smarthealth.service.AuditLogService;
import com.smarthealth.service.JwtService;
import com.smarthealth.service.WhitelistService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminHandler {

    private final WhitelistService whitelistService;
    private final AuditLogService auditLogService;
    private final AppointmentService appointmentService;

    public AdminHandler(WhitelistService whitelistService,
                        AuditLogService auditLogService,
                        AppointmentService appointmentService) {
        this.whitelistService = whitelistService;
        this.auditLogService = auditLogService;
        this.appointmentService = appointmentService;
    }

    @GetMapping("/whitelist")
    public ApiResponse<List<Map<String, Object>>> listWhitelist() {
        return ApiResponse.ok(whitelistService.listAllMasked());
    }

    @PostMapping("/whitelist/patient")
    public ApiResponse<WhitelistEntry> addPatient(HttpServletRequest req, @RequestBody Map<String, String> body) {
        return ApiResponse.ok(whitelistService.addPatientWhitelist(principal(req).userId(), body.get("realName"), body.get("idCard")));
    }

    @PostMapping("/whitelist/staff")
    public ApiResponse<WhitelistEntry> submitStaff(HttpServletRequest req, @RequestBody Map<String, String> body) {
        Role targetRole = Role.valueOf(body.get("targetRole"));
        return ApiResponse.ok(whitelistService.submitStaffApplication(
                principal(req).userId(), targetRole, body.get("realName"), body.get("idCard"), body.get("licenseNo")));
    }

    @PostMapping("/whitelist/{id}/first-review")
    public ApiResponse<WhitelistEntry> firstReview(HttpServletRequest req, @PathVariable Long id,
                                                   @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(whitelistService.firstReview(
                principal(req).userId(), id, Boolean.TRUE.equals(body.get("approved")), (String) body.get("comment")));
    }

    @PostMapping("/whitelist/{id}/second-review")
    public ApiResponse<WhitelistEntry> secondReview(HttpServletRequest req, @PathVariable Long id,
                                                    @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(whitelistService.secondReview(
                principal(req).userId(), id, Boolean.TRUE.equals(body.get("approved")), (String) body.get("comment")));
    }

    @PostMapping("/whitelist/{id}/revoke")
    public ApiResponse<WhitelistEntry> revoke(HttpServletRequest req, @PathVariable Long id,
                                              @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(whitelistService.revokeOrFreeze(
                principal(req).userId(), id, Boolean.TRUE.equals(body.get("violation")), (String) body.get("reason")));
    }

    @PostMapping("/appointments/{id}/no-show")
    public ApiResponse<Appointment> markNoShow(HttpServletRequest req, @PathVariable Long id) {
        return ApiResponse.ok(appointmentService.markNoShow(principal(req).userId(), id));
    }

    @GetMapping("/audit-logs")
    public ApiResponse<List<AuditLog>> auditLogs() {
        return ApiResponse.ok(auditLogService.latestLogs());
    }

    @GetMapping("/rules")
    public ApiResponse<Map<String, Object>> platformRules() {
        return ApiResponse.ok(Map.of(
                "advanceBookingDays", 7,
                "dailyReleaseTime", "08:00",
                "cancelHoursBefore", 2,
                "noShowThreshold", 3,
                "noShowLockDays", 30,
                "rxValidHours", 72,
                "aiDailyFreeLimit", 5,
                "aiMaxRoundsPerSession", 20,
                "restrictedCategories", List.of("NARCOTIC", "PSYCHOTROPIC", "SPECIAL_COMPOUND", "COLD_CHAIN")
        ));
    }

    private JwtService.AuthPrincipal principal(HttpServletRequest req) {
        return (JwtService.AuthPrincipal) req.getAttribute(AuthContextInterceptor.ATTR_PRINCIPAL);
    }
}
