package com.smarthealth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MainFlowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void testFullEndToEndMedicalClosedLoopAndRbac() throws Exception {
        // 1. Health check & drug catalog
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"));

        mockMvc.perform(get("/api/drugs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(8));

        // 2. Patient SMS login + Real-name whitelist verification
        String smsResp = mockMvc.perform(post("/api/auth/sms-code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800138999\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String code = objectMapper.readTree(smsResp).path("data").path("demoCode").asText();

        String loginResp = mockMvc.perform(post("/api/auth/patient-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("phone", "13800138999", "code", code))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String patientToken = objectMapper.readTree(loginResp).path("data").path("token").asText();

        // RBAC check: Patient cannot call doctor or admin APIs
        mockMvc.perform(get("/api/doctor/consultations").header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isForbidden());

        String verifyResp = mockMvc.perform(post("/api/auth/verify-realname")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("realName", "测试患者乙", "idCard", "14010519920308432X"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verified").value(true))
                .andReturn().getResponse().getContentAsString();
        patientToken = objectMapper.readTree(verifyResp).path("data").path("token").asText();

        // 3. AI Triage
        mockMvc.perform(post("/api/triage/analyze")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"symptoms\":\"发烧两天伴有轻微咳嗽\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.allowBooking").value(true));

        // 4. Book slot & pay callback
        String slotsResp = mockMvc.perform(get("/api/appointments/slots").header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long slotId = objectMapper.readTree(slotsResp).path("data").get(0).path("id").asLong();

        String apptResp = mockMvc.perform(post("/api/appointments")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("slotId", slotId))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long apptId = objectMapper.readTree(apptResp).path("data").path("id").asLong();

        mockMvc.perform(post("/api/appointments/" + apptId + "/pay-callback")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));

        // 5. Start consultation
        String consultResp = mockMvc.perform(post("/api/consultations")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "appointmentId", apptId,
                                "chiefComplaint", "咽痛咳嗽两天",
                                "allergyHistory", "无药物过敏"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long consultId = objectMapper.readTree(consultResp).path("data").path("id").asLong();

        // 6. Doctor login, accept, AI decision, Rx compliance audit, prescribe
        String doctorToken = staffLogin("doctor1");
        mockMvc.perform(post("/api/doctor/consultations/" + consultId + "/accept")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/doctor/consultations/" + consultId + "/ai-decision")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confirmedByDoctor").value(false));

        Map<String, Object> item = Map.of("drugCode", "D004", "dosage", "10ml", "dailyDose", 3, "frequency", "每日3次", "days", 3, "quantity", 2);
        mockMvc.perform(post("/api/compliance/rx-audit")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "consultationId", consultId, "diagnosis", "急性咽炎", "allergyHistory", "无", "items", List.of(item)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.riskLevel").value("LOW"));

        String rxResp = mockMvc.perform(post("/api/doctor/prescriptions")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "consultationId", consultId, "diagnosis", "急性咽炎", "doctorConfirmed", true, "items", List.of(item)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_PHARMACIST"))
                .andReturn().getResponse().getContentAsString();
        long rxId = objectMapper.readTree(rxResp).path("data").path("id").asLong();

        // 7. Pharmacist approves prescription -> generates rxCode
        String pharmacistToken = staffLogin("pharmacist1");
        String reviewResp = mockMvc.perform(post("/api/pharmacy/prescriptions/" + rxId + "/review")
                        .header("Authorization", "Bearer " + pharmacistToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", true, "comment", "合理用药审核通过"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andReturn().getResponse().getContentAsString();
        JsonNode rxData = objectMapper.readTree(reviewResp).path("data");
        String rxCode = rxData.path("rxCode").asText();
        String rxSig = rxData.path("rxSignature").asText();
        String traceCode = rxData.path("items").get(0).path("expectedTraceCode").asText();
        assertFalse(rxCode.isBlank());

        // 8. Pharmacy staff scans & dispenses
        String staffToken = staffLogin("pharmacy1");
        mockMvc.perform(post("/api/pharmacy/verify")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "rxCode", rxCode, "rxSignature", rxSig, "traceCodes", List.of(traceCode)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verifiedPassed").value(true))
                .andExpect(jsonPath("$.data.status").value("DISPENSED"));

        // 9. Patient AI health follow-up
        mockMvc.perform(post("/api/ai/health-consult")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "consultationId", consultId, "question", "服药期间饮食注意什么？", "disclaimerAccepted", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.intercepted").value(false));

        // 10. Admin checks audit logs
        String adminToken = staffLogin("admin1");
        mockMvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").isNotEmpty());
    }

    private String staffLogin(String username) throws Exception {
        String resp = mockMvc.perform(post("/api/auth/staff-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", "MedDemo@2026"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(resp).path("data").path("token").asText();
    }
}
