package com.smarthealth.service;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.Role;
import com.smarthealth.model.SmsCode;
import com.smarthealth.model.User;
import com.smarthealth.model.repo.SmsCodeRepository;
import com.smarthealth.model.repo.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Pattern PHONE_REGEX = Pattern.compile("^1[3-9]\\d{9}$");
    private final UserRepository userRepository;
    private final SmsCodeRepository smsCodeRepository;
    private final PrivacyCryptoService cryptoService;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository userRepository,
                       SmsCodeRepository smsCodeRepository,
                       PrivacyCryptoService cryptoService,
                       JwtService jwtService,
                       AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.smsCodeRepository = smsCodeRepository;
        this.cryptoService = cryptoService;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Map<String, Object> sendSmsCode(String phone) {
        validatePhone(phone);
        String phoneHash = cryptoService.sha256Hex(phone);
        String code = String.format("%06d", random.nextInt(1_000_000));
        SmsCode sms = new SmsCode();
        sms.setPhoneHash(phoneHash);
        sms.setCode(code);
        sms.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        sms.setUsed(false);
        sms.setFailCount(0);
        smsCodeRepository.save(sms);

        String masked = cryptoService.maskPhone(phone);
        auditLogService.record(null, "PATIENT", "SEND_SMS_CODE", "AUTH", masked,
                "向脱敏手机号发送登录验证码", "SUCCESS");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("maskedPhone", masked);
        result.put("expiresInSeconds", 300);
        result.put("demoCode", code);
        return result;
    }

    @Transactional
    public Map<String, Object> patientLogin(String phone, String code) {
        validatePhone(phone);
        if (code == null || !code.matches("^\\d{6}$")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_SMS_CODE", "验证码须为 6 位数字");
        }
        String phoneHash = cryptoService.sha256Hex(phone);
        SmsCode sms = smsCodeRepository.findTopByPhoneHashOrderByCreatedAtDesc(phoneHash)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "CODE_NOT_FOUND", "请先获取验证码"));

        LocalDateTime now = LocalDateTime.now();
        if (sms.getLockedUntil() != null && now.isBefore(sms.getLockedUntil())) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "SMS_LOCKED", "验证码连续错误次数过多，请 15 分钟后重试");
        }
        if (sms.isUsed()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "CODE_USED", "验证码已使用，请重新获取");
        }
        if (now.isAfter(sms.getExpiresAt())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "CODE_EXPIRED", "验证码已过期，请重新获取");
        }
        if (!sms.getCode().equals(code)) {
            int fails = sms.getFailCount() + 1;
            sms.setFailCount(fails);
            if (fails >= 5) {
                sms.setLockedUntil(now.plusMinutes(15));
            }
            smsCodeRepository.save(sms);
            auditLogService.record(null, "PATIENT", "PATIENT_LOGIN", "AUTH", cryptoService.maskPhone(phone),
                    "短信验证码校验失败，累计失败次数=" + fails, "FAILED");
            if (fails >= 5) {
                throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "SMS_LOCKED", "验证码连续错误 5 次，已锁定 15 分钟");
            }
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "CODE_MISMATCH", "验证码错误");
        }

        sms.setUsed(true);
        smsCodeRepository.save(sms);

        User user = userRepository.findByPhoneHash(phoneHash).orElseGet(() -> {
            User created = new User();
            created.setPhoneEncrypted(cryptoService.encrypt(phone));
            created.setPhoneHash(phoneHash);
            created.setPhoneMasked(cryptoService.maskPhone(phone));
            created.setRole(Role.PATIENT);
            created.setVerified(false);
            created.setStatus("ACTIVE");
            return userRepository.save(created);
        });

        checkAccountStatus(user);
        String token = jwtService.generateToken(user.getId(), user.getRole(), user.isVerified());
        auditLogService.record(user.getId(), user.getRole().name(), "PATIENT_LOGIN", "USER",
                String.valueOf(user.getId()), "患者验证码登录成功", "SUCCESS");
        return buildLoginResponse(user, token);
    }

    @Transactional
    public Map<String, Object> staffLogin(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_CREDENTIALS", "账号与密码不能为空");
        }
        User user = userRepository.findByUsername(username.trim())
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "账号或密码错误"));
        checkAccountStatus(user);
        if (user.getPasswordHash() == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            auditLogService.record(user.getId(), user.getRole().name(), "STAFF_LOGIN", "USER",
                    String.valueOf(user.getId()), "专业角色登录密码错误", "FAILED");
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "账号或密码错误");
        }
        String token = jwtService.generateToken(user.getId(), user.getRole(), true);
        auditLogService.record(user.getId(), user.getRole().name(), "STAFF_LOGIN", "USER",
                String.valueOf(user.getId()), "专业角色登录成功", "SUCCESS");
        return buildLoginResponse(user, token);
    }

    public Map<String, Object> getMaskedProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "用户不存在"));
        return toMaskedUserMap(user);
    }

    public String encodePassword(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    private void validatePhone(String phone) {
        if (phone == null || !PHONE_REGEX.matcher(phone).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_PHONE", "手机号格式错误，请输入 11 位中国大陆手机号");
        }
    }

    private void checkAccountStatus(User user) {
        if ("REVOKED".equals(user.getStatus())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCOUNT_REVOKED", "账号已注销，无法登录");
        }
        if ("FROZEN".equals(user.getStatus()) && user.getFrozenUntil() != null
                && LocalDateTime.now().isBefore(user.getFrozenUntil())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCOUNT_FROZEN",
                    "账号因违规已移出白名单并冻结 90 天，解冻时间：" + user.getFrozenUntil());
        }
    }

    private Map<String, Object> buildLoginResponse(User user, String token) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("token", token);
        res.put("role", user.getRole().name());
        res.put("redirectPath", user.getRole().getDefaultRoute());
        res.put("verified", user.isVerified());
        res.put("user", toMaskedUserMap(user));
        return res;
    }

    public Map<String, Object> toMaskedUserMap(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("username", user.getUsername());
        map.put("role", user.getRole().name());
        map.put("department", user.getDepartment());
        map.put("phoneMasked", user.getPhoneMasked());
        map.put("realNameMasked", user.getRealNameMasked());
        map.put("idCardMasked", user.getIdCardMasked());
        map.put("verified", user.isVerified());
        map.put("status", user.getStatus());
        map.put("noShowCount", user.getNoShowCount());
        map.put("bookingLockedUntil", user.getBookingLockedUntil());
        return map;
    }
}
