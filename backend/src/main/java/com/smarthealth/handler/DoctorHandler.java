package com.smarthealth.handler;

import com.smarthealth.common.ApiResponse;
import com.smarthealth.common.AuthContextInterceptor;
import com.smarthealth.model.Consultation;
import com.smarthealth.model.RxComplianceAudit;
import com.smarthealth.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DoctorHandler {

    private final ConsultationService consultationService;
    private final PrescriptionService prescriptionService;
    private final AiClinicalDecisionService aiClinicalDecisionService;
    private final RxComplianceService rxComplianceService;

    public DoctorHandler(ConsultationService consultationService,
                         PrescriptionService prescriptionService,
                         AiClinicalDecisionService aiClinicalDecisionService,
                         RxComplianceService rxComplianceService) {
        this.consultationService = consultationService;
        this.prescriptionService = prescriptionService;
        this.aiClinicalDecisionService = aiClinicalDecisionService;
        this.rxComplianceService = rxComplianceService;
    }

    @GetMapping("/doctor/consultations")
    public ApiResponse<List<Consultation>> doctorQueue(HttpServletRequest req) {
        return ApiResponse.ok(consultationService.listByDoctor(principal(req).userId()));
    }

    @PostMapping("/doctor/consultations/{id}/accept")
    public ApiResponse<Consultation> accept(HttpServletRequest req, @PathVariable Long id) {
        return ApiResponse.ok(consultationService.doctorAccept(principal(req).userId(), id));
    }

    @PostMapping("/doctor/consultations/{id}/complete")
    public ApiResponse<Consultation> complete(HttpServletRequest req, @PathVariable Long id,
                                              @RequestBody(required = false) Map<String, String> body) {
        String conclusion = body == null ? null : body.get("conclusion");
        return ApiResponse.ok(consultationService.doctorComplete(principal(req).userId(), id, conclusion));
    }

    @PostMapping("/doctor/consultations/{id}/reject")
    public ApiResponse<Consultation> rejectOrTransfer(HttpServletRequest req, @PathVariable Long id,
                                                      @RequestBody Map<String, String> body) {
        String status = body.getOrDefault("targetStatus", "REJECTED");
        return ApiResponse.ok(consultationService.doctorRejectOrTransfer(principal(req).userId(), id, status, body.get("reason")));
    }

    @PostMapping("/doctor/consultations/{id}/ai-decision")
    public ApiResponse<Map<String, Object>> aiDecision(HttpServletRequest req, @PathVariable Long id) {
        return ApiResponse.ok(aiClinicalDecisionService.generateDecisionDraft(principal(req).userId(), id));
    }

    @GetMapping("/doctor/prescriptions")
    public ApiResponse<List<Map<String, Object>>> doctorPrescriptions(HttpServletRequest req) {
        return ApiResponse.ok(prescriptionService.listByDoctor(principal(req).userId()));
    }

    @PostMapping("/doctor/prescriptions")
    @SuppressWarnings("unchecked")
    public ApiResponse<Map<String, Object>> createPrescription(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        Long consultationId = ((Number) body.get("consultationId")).longValue();
        String diagnosis = (String) body.get("diagnosis");
        boolean confirmed = Boolean.TRUE.equals(body.get("doctorConfirmed"));
        List<Map<String, Object>> rawItems = (List<Map<String, Object>>) body.get("items");
        return ApiResponse.ok(prescriptionService.createPrescription(
                principal(req).userId(), consultationId, diagnosis, confirmed, parseItems(rawItems)));
    }

    @PutMapping("/doctor/prescriptions/{id}/resubmit")
    @SuppressWarnings("unchecked")
    public ApiResponse<Map<String, Object>> resubmit(HttpServletRequest req, @PathVariable Long id,
                                                     @RequestBody Map<String, Object> body) {
        String diagnosis = (String) body.get("diagnosis");
        boolean confirmed = Boolean.TRUE.equals(body.get("doctorConfirmed"));
        List<Map<String, Object>> rawItems = (List<Map<String, Object>>) body.get("items");
        return ApiResponse.ok(prescriptionService.resubmitAfterReject(
                principal(req).userId(), id, diagnosis, confirmed, parseItems(rawItems)));
    }

    @PostMapping("/compliance/rx-audit")
    @SuppressWarnings("unchecked")
    public ApiResponse<Map<String, Object>> auditRx(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        JwtService.AuthPrincipal p = principal(req);
        Long rxId = body.get("prescriptionId") == null ? null : ((Number) body.get("prescriptionId")).longValue();
        Long consultId = body.get("consultationId") == null ? null : ((Number) body.get("consultationId")).longValue();
        List<Map<String, Object>> rawItems = (List<Map<String, Object>>) body.get("items");
        return ApiResponse.ok(rxComplianceService.auditPrescription(
                p.userId(), p.role().name(), rxId, consultId,
                (String) body.get("allergyHistory"), (String) body.get("diagnosis"), parseItems(rawItems)));
    }

    @GetMapping("/compliance/rx-audit/{prescriptionId}")
    public ApiResponse<List<RxComplianceAudit>> auditHistory(@PathVariable Long prescriptionId) {
        return ApiResponse.ok(rxComplianceService.listByPrescription(prescriptionId));
    }

    private List<PrescriptionService.RxItemInput> parseItems(List<Map<String, Object>> raw) {
        if (raw == null) {
            return List.of();
        }
        return raw.stream().map(m -> new PrescriptionService.RxItemInput(
                String.valueOf(m.get("drugCode")),
                m.get("dosage") == null ? "每次1粒" : String.valueOf(m.get("dosage")),
                m.get("dailyDose") == null ? 1 : ((Number) m.get("dailyDose")).intValue(),
                m.get("frequency") == null ? "每日3次" : String.valueOf(m.get("frequency")),
                m.get("days") == null ? 3 : ((Number) m.get("days")).intValue(),
                m.get("quantity") == null ? 1 : ((Number) m.get("quantity")).intValue()
        )).toList();
    }

    private JwtService.AuthPrincipal principal(HttpServletRequest req) {
        return (JwtService.AuthPrincipal) req.getAttribute(AuthContextInterceptor.ATTR_PRINCIPAL);
    }
}
