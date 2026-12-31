package com.smarthealth.handler;

import com.smarthealth.common.ApiResponse;
import com.smarthealth.common.AuthContextInterceptor;
import com.smarthealth.model.PrescriptionVerification;
import com.smarthealth.service.JwtService;
import com.smarthealth.service.PrescriptionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pharmacy")
public class PharmacyHandler {

    private final PrescriptionService prescriptionService;

    public PharmacyHandler(PrescriptionService prescriptionService) {
        this.prescriptionService = prescriptionService;
    }

    @GetMapping("/prescriptions/pending")
    public ApiResponse<List<Map<String, Object>>> pendingPrescriptions() {
        return ApiResponse.ok(prescriptionService.listPendingForPharmacist());
    }

    @PostMapping("/prescriptions/{id}/review")
    public ApiResponse<Map<String, Object>> review(HttpServletRequest req, @PathVariable Long id,
                                                   @RequestBody Map<String, Object> body) {
        JwtService.AuthPrincipal p = (JwtService.AuthPrincipal) req.getAttribute(AuthContextInterceptor.ATTR_PRINCIPAL);
        boolean approved = Boolean.TRUE.equals(body.get("approved"));
        String comment = (String) body.get("comment");
        return ApiResponse.ok(prescriptionService.pharmacistReview(p.userId(), id, approved, comment));
    }

    @PostMapping("/verify")
    @SuppressWarnings("unchecked")
    public ApiResponse<Map<String, Object>> verifyAndDispense(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        JwtService.AuthPrincipal p = (JwtService.AuthPrincipal) req.getAttribute(AuthContextInterceptor.ATTR_PRINCIPAL);
        String rxCode = (String) body.get("rxCode");
        String rxSignature = (String) body.get("rxSignature");
        List<String> traceCodes = (List<String>) body.get("traceCodes");
        return ApiResponse.ok(prescriptionService.verifyAndDispense(p.userId(), rxCode, rxSignature, traceCodes));
    }

    @GetMapping("/verifications")
    public ApiResponse<List<PrescriptionVerification>> listVerifications() {
        return ApiResponse.ok(prescriptionService.listVerifications());
    }
}
