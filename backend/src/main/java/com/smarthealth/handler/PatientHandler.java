package com.smarthealth.handler;

import com.smarthealth.common.ApiResponse;
import com.smarthealth.common.AuthContextInterceptor;
import com.smarthealth.model.AiConsultationLog;
import com.smarthealth.model.Appointment;
import com.smarthealth.model.Consultation;
import com.smarthealth.model.ConsultationMessage;
import com.smarthealth.model.ScheduleSlot;
import com.smarthealth.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PatientHandler {

    private final TriageService triageService;
    private final AppointmentService appointmentService;
    private final ConsultationService consultationService;
    private final PrescriptionService prescriptionService;
    private final AiHealthAgentService aiHealthAgentService;

    public PatientHandler(TriageService triageService,
                          AppointmentService appointmentService,
                          ConsultationService consultationService,
                          PrescriptionService prescriptionService,
                          AiHealthAgentService aiHealthAgentService) {
        this.triageService = triageService;
        this.appointmentService = appointmentService;
        this.consultationService = consultationService;
        this.prescriptionService = prescriptionService;
        this.aiHealthAgentService = aiHealthAgentService;
    }

    @PostMapping("/triage/analyze")
    public ApiResponse<Map<String, Object>> triage(HttpServletRequest req, @RequestBody Map<String, String> body) {
        return ApiResponse.ok(triageService.analyzeSymptoms(principal(req).userId(), body.get("symptoms")));
    }

    @GetMapping("/appointments/slots")
    public ApiResponse<List<ScheduleSlot>> listSlots() {
        return ApiResponse.ok(appointmentService.listAvailableSlots());
    }

    @GetMapping("/appointments/my")
    public ApiResponse<List<Appointment>> myAppointments(HttpServletRequest req) {
        return ApiResponse.ok(appointmentService.listPatientAppointments(principal(req).userId()));
    }

    @PostMapping("/appointments")
    public ApiResponse<Appointment> createAppointment(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        Long slotId = ((Number) body.get("slotId")).longValue();
        return ApiResponse.ok(appointmentService.createAppointment(principal(req).userId(), slotId));
    }

    @PostMapping("/appointments/{id}/pay-callback")
    public ApiResponse<Appointment> payCallback(@PathVariable Long id) {
        return ApiResponse.ok(appointmentService.payCallback(id));
    }

    @PostMapping("/appointments/{id}/cancel")
    public ApiResponse<Appointment> cancel(HttpServletRequest req, @PathVariable Long id,
                                           @RequestBody(required = false) Map<String, String> body) {
        String reason = body == null ? null : body.get("reason");
        return ApiResponse.ok(appointmentService.cancelAppointment(principal(req).userId(), id, reason));
    }

    @PostMapping("/consultations")
    public ApiResponse<Consultation> createConsultation(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        Long appointmentId = ((Number) body.get("appointmentId")).longValue();
        return ApiResponse.ok(consultationService.createConsultation(
                principal(req).userId(),
                appointmentId,
                (String) body.get("chiefComplaint"),
                (String) body.get("medicalHistory"),
                (String) body.get("allergyHistory"),
                (String) body.get("attachmentUrls")
        ));
    }

    @GetMapping("/consultations/my")
    public ApiResponse<List<Consultation>> myConsultations(HttpServletRequest req) {
        return ApiResponse.ok(consultationService.listByPatient(principal(req).userId()));
    }

    @GetMapping("/consultations/{id}/messages")
    public ApiResponse<List<ConsultationMessage>> messages(@PathVariable Long id) {
        return ApiResponse.ok(consultationService.listMessages(id));
    }

    @PostMapping("/consultations/{id}/messages")
    public ApiResponse<ConsultationMessage> sendMessage(HttpServletRequest req, @PathVariable Long id,
                                                        @RequestBody Map<String, String> body) {
        JwtService.AuthPrincipal p = principal(req);
        return ApiResponse.ok(consultationService.sendMessage(p.userId(), p.role().name(), id, body.get("content")));
    }

    @GetMapping("/patient/prescriptions")
    public ApiResponse<List<Map<String, Object>>> myPrescriptions(HttpServletRequest req) {
        return ApiResponse.ok(prescriptionService.listForPatient(principal(req).userId()));
    }

    @GetMapping("/patient/prescriptions/{id}")
    public ApiResponse<Map<String, Object>> prescriptionDetail(HttpServletRequest req, @PathVariable Long id) {
        return ApiResponse.ok(prescriptionService.getForPatient(principal(req).userId(), id));
    }

    @PostMapping("/ai/health-consult")
    public ApiResponse<Map<String, Object>> aiHealthConsult(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        Long consultationId = body.get("consultationId") == null ? null : ((Number) body.get("consultationId")).longValue();
        boolean accepted = Boolean.TRUE.equals(body.get("disclaimerAccepted"));
        return ApiResponse.ok(aiHealthAgentService.ask(
                principal(req).userId(),
                (String) body.get("sessionId"),
                consultationId,
                (String) body.get("question"),
                accepted
        ));
    }

    @GetMapping("/ai/health-consult/history")
    public ApiResponse<List<AiConsultationLog>> aiHealthHistory(HttpServletRequest req) {
        return ApiResponse.ok(aiHealthAgentService.history(principal(req).userId()));
    }

    private JwtService.AuthPrincipal principal(HttpServletRequest req) {
        return (JwtService.AuthPrincipal) req.getAttribute(AuthContextInterceptor.ATTR_PRINCIPAL);
    }
}
