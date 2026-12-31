package com.smarthealth;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.Role;
import com.smarthealth.model.SmsCode;
import com.smarthealth.model.User;
import com.smarthealth.model.WhitelistEntry;
import com.smarthealth.model.repo.SmsCodeRepository;
import com.smarthealth.model.repo.UserRepository;
import com.smarthealth.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PrivacyAndAuthTest {

    @Autowired private PrivacyCryptoService cryptoService;
    @Autowired private JwtService jwtService;
    @Autowired private AuthService authService;
    @Autowired private WhitelistService whitelistService;
    @Autowired private SmsCodeRepository smsCodeRepository;
    @Autowired private UserRepository userRepository;

    @Test
    void testPrivacyEncryptionMaskingAndScrubbing() {
        String enc = cryptoService.encrypt("140105199501011234");
        assertNotEquals("140105199501011234", enc);
        assertEquals("140105199501011234", cryptoService.decrypt(enc));
        assertEquals("138****8000", cryptoService.maskPhone("13812348000"));
        assertEquals("1401**********1234", cryptoService.maskIdCard("140105199501011234"));
        assertEquals("张*", cryptoService.maskName("张三"));
        assertEquals("测***甲", cryptoService.maskName("测试患者甲"));

        String scrubbed = cryptoService.scrubFreeText("联系13812348000，证件140105199501011234");
        assertFalse(scrubbed.contains("13812348000"));
        assertFalse(scrubbed.contains("140105199501011234"));
        assertTrue(scrubbed.contains("138****8000"));
    }

    @Test
    void testJwtGenerationAndValidation() {
        String token = jwtService.generateToken(99L, Role.DOCTOR, true);
        JwtService.AuthPrincipal p = jwtService.parseToken(token);
        assertEquals(99L, p.userId());
        assertEquals(Role.DOCTOR, p.role());
        assertTrue(p.verified());

        assertThrows(BusinessException.class, () -> jwtService.parseToken("invalid.token"));
        assertThrows(BusinessException.class, () -> jwtService.parseToken(token + "tampered"));
    }

    @Test
    void testPatientSmsLoginExceptionsAndReuse() {
        assertThrows(BusinessException.class, () -> authService.sendSmsCode("12345"));

        Map<String, Object> sent = authService.sendSmsCode("13800138001");
        String code = (String) sent.get("demoCode");
        assertEquals("138****8001", sent.get("maskedPhone"));

        Map<String, Object> login1 = authService.patientLogin("13800138001", code);
        assertNotNull(login1.get("token"));
        assertEquals("PATIENT", login1.get("role"));

        // Reuse used code -> 401
        assertThrows(BusinessException.class, () -> authService.patientLogin("13800138001", code));

        // Duplicate registration reuses same user ID
        String code2 = (String) authService.sendSmsCode("13800138001").get("demoCode");
        Map<String, Object> login2 = authService.patientLogin("13800138001", code2);
        assertEquals(((Map<?, ?>) login1.get("user")).get("id"), ((Map<?, ?>) login2.get("user")).get("id"));

        // Expired code -> 401
        String code3 = (String) authService.sendSmsCode("13800138002").get("demoCode");
        SmsCode sms = smsCodeRepository.findTopByPhoneHashOrderByCreatedAtDesc(cryptoService.sha256Hex("13800138002")).orElseThrow();
        sms.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        smsCodeRepository.save(sms);
        assertThrows(BusinessException.class, () -> authService.patientLogin("13800138002", code3));

        // 5 consecutive wrong codes -> 429 lockout
        authService.sendSmsCode("13800138003");
        for (int i = 0; i < 4; i++) {
            assertThrows(BusinessException.class, () -> authService.patientLogin("13800138003", "000000"));
        }
        BusinessException lockEx = assertThrows(BusinessException.class, () -> authService.patientLogin("13800138003", "000000"));
        assertEquals("SMS_LOCKED", lockEx.getErrorCode());
    }

    @Test
    void testPatientWhitelistAndStaffDualReview() {
        String code = (String) authService.sendSmsCode("13800138010").get("demoCode");
        Map<String, Object> login = authService.patientLogin("13800138010", code);
        Long patientId = ((Number) ((Map<?, ?>) login.get("user")).get("id")).longValue();

        // Not in whitelist -> 403
        assertThrows(BusinessException.class, () ->
                whitelistService.verifyPatientRealName(patientId, "未知人", "140105199901019999"));

        // Match seeded whitelist entry
        Map<String, Object> verified = whitelistService.verifyPatientRealName(patientId, "测试患者甲", "140105199501011234");
        assertEquals(true, verified.get("verified"));
        assertEquals("1401**********1234", verified.get("idCardMasked"));

        // 5 failed attempts lock
        String codeB = (String) authService.sendSmsCode("13800138011").get("demoCode");
        Long patientB = ((Number) ((Map<?, ?>) authService.patientLogin("13800138011", codeB).get("user")).get("id")).longValue();
        for (int i = 0; i < 4; i++) {
            assertThrows(BusinessException.class, () -> whitelistService.verifyPatientRealName(patientB, "错名", "140105199501011234"));
        }
        BusinessException lockEx = assertThrows(BusinessException.class,
                () -> whitelistService.verifyPatientRealName(patientB, "错名", "140105199501011234"));
        assertEquals("VERIFY_LOCKED", lockEx.getErrorCode());

        // Staff dual review + violation freeze 90 days
        User admin = userRepository.findByUsername("admin1").orElseThrow();
        WhitelistEntry app = whitelistService.submitStaffApplication(admin.getId(), Role.DOCTOR, "新医生", "140105198801011111", "LIC-2026-001");
        assertEquals("PENDING_FIRST", app.getStatus());
        assertThrows(BusinessException.class, () -> whitelistService.secondReview(admin.getId(), app.getId(), true, "跳级"));

        WhitelistEntry afterFirst = whitelistService.firstReview(admin.getId(), app.getId(), true, "初审通过");
        assertEquals("PENDING_SECOND", afterFirst.getStatus());
        WhitelistEntry afterSecond = whitelistService.secondReview(admin.getId(), app.getId(), true, "复审通过");
        assertEquals("APPROVED", afterSecond.getStatus());

        WhitelistEntry frozen = whitelistService.revokeOrFreeze(admin.getId(), app.getId(), true, "违规操作");
        assertEquals("FROZEN", frozen.getStatus());
        assertNotNull(frozen.getFrozenUntil());
    }

    @Test
    void testStaffLoginAndFrozenAccount() {
        Map<String, Object> docLogin = authService.staffLogin("doctor1", "MedDemo@2026");
        assertEquals("DOCTOR", docLogin.get("role"));
        assertEquals("/doctor", docLogin.get("redirectPath"));

        assertThrows(BusinessException.class, () -> authService.staffLogin("doctor1", "wrongPass"));

        User doc = userRepository.findByUsername("doctor1").orElseThrow();
        doc.setStatus("FROZEN");
        doc.setFrozenUntil(LocalDateTime.now().plusDays(90));
        userRepository.save(doc);
        BusinessException ex = assertThrows(BusinessException.class, () -> authService.staffLogin("doctor1", "MedDemo@2026"));
        assertEquals("ACCOUNT_FROZEN", ex.getErrorCode());
    }
}
