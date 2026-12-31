package com.smarthealth.service;

import com.smarthealth.common.BusinessException;
import com.smarthealth.model.Role;
import com.smarthealth.model.User;
import com.smarthealth.model.WhitelistEntry;
import com.smarthealth.model.repo.UserRepository;
import com.smarthealth.model.repo.WhitelistEntryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class WhitelistService {

    private static final Pattern ID_CARD_REGEX = Pattern.compile("^[1-9]\\d{5}(19|20)\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])\\d{3}[\\dXx]$");

    private final WhitelistEntryRepository whitelistRepository;
    private final UserRepository userRepository;
    private final PrivacyCryptoService cryptoService;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;

    public WhitelistService(WhitelistEntryRepository whitelistRepository,
                            UserRepository userRepository,
                            PrivacyCryptoService cryptoService,
                            JwtService jwtService,
                            AuditLogService auditLogService) {
        this.whitelistRepository = whitelistRepository;
        this.userRepository = userRepository;
        this.cryptoService = cryptoService;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Map<String, Object> verifyPatientRealName(Long userId, String realName, String rawIdCard) {
        if (realName == null || realName.isBlank() || rawIdCard == null || !ID_CARD_REGEX.matcher(rawIdCard.trim()).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_IDENTITY", "请输入有效的姓名和 18 位身份证号");
        }
        String normalizedName = realName.trim();
        String normalizedIdCard = rawIdCard.trim().toUpperCase();

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "用户不存在"));

        LocalDateTime now = LocalDateTime.now();
        if (user.getVerifyLockedUntil() != null && now.isBefore(user.getVerifyLockedUntil())) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "VERIFY_LOCKED", "实名白名单校验连续失败过多，请 30 分钟后重试");
        }

        String idCardHash = cryptoService.sha256Hex(normalizedIdCard);
        Optional<WhitelistEntry> entryOpt = whitelistRepository
                .findFirstByEntryTypeAndIdCardHashAndStatus("PATIENT", idCardHash, "APPROVED");

        boolean matched = entryOpt.isPresent()
                && normalizedName.equals(cryptoService.decrypt(entryOpt.get().getRealNameEncrypted()));

        if (!matched) {
            int fails = user.getVerifyFailCount() + 1;
            user.setVerifyFailCount(fails);
            if (fails >= 5) {
                user.setVerifyLockedUntil(now.plusMinutes(30));
            }
            userRepository.save(user);
            auditLogService.record(userId, user.getRole().name(), "PATIENT_WHITELIST_VERIFY", "USER",
                    String.valueOf(userId), "患者实名白名单双重校验失败，累计失败=" + fails, "FAILED");
            if (fails >= 5) {
                throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "VERIFY_LOCKED", "连续 5 次未通过实名白名单校验，已锁定 30 分钟");
            }
            throw new BusinessException(HttpStatus.FORBIDDEN, "WHITELIST_MISMATCH", "姓名与身份证号未匹配医院预置白名单，无法发起问诊");
        }

        user.setRealNameEncrypted(cryptoService.encrypt(normalizedName));
        user.setRealNameMasked(cryptoService.maskName(normalizedName));
        user.setIdCardEncrypted(cryptoService.encrypt(normalizedIdCard));
        user.setIdCardHash(idCardHash);
        user.setIdCardMasked(cryptoService.maskIdCard(normalizedIdCard));
        user.setVerified(true);
        user.setVerifyFailCount(0);
        user.setVerifyLockedUntil(null);
        userRepository.save(user);

        String refreshedToken = jwtService.generateToken(user.getId(), user.getRole(), true);
        auditLogService.record(userId, user.getRole().name(), "PATIENT_WHITELIST_VERIFY", "USER",
                String.valueOf(userId), "患者实名白名单校验通过：" + user.getRealNameMasked(), "SUCCESS");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("verified", true);
        res.put("token", refreshedToken);
        res.put("realNameMasked", user.getRealNameMasked());
        res.put("idCardMasked", user.getIdCardMasked());
        return res;
    }

    @Transactional
    public WhitelistEntry addPatientWhitelist(Long adminId, String realName, String idCard) {
        if (realName == null || realName.isBlank() || idCard == null || !ID_CARD_REGEX.matcher(idCard.trim()).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_IDENTITY", "白名单姓名或身份证号格式非法");
        }
        String normalizedId = idCard.trim().toUpperCase();
        WhitelistEntry entry = new WhitelistEntry();
        entry.setEntryType("PATIENT");
        entry.setTargetRole(Role.PATIENT);
        entry.setRealNameEncrypted(cryptoService.encrypt(realName.trim()));
        entry.setRealNameMasked(cryptoService.maskName(realName.trim()));
        entry.setIdCardHash(cryptoService.sha256Hex(normalizedId));
        entry.setStatus("APPROVED");
        entry.setFirstReviewerId(adminId);
        entry.setSecondReviewerId(adminId);
        entry.setReviewComment("医院管理后台导入患者白名单");
        WhitelistEntry saved = whitelistRepository.save(entry);
        auditLogService.record(adminId, "ADMIN", "ADD_PATIENT_WHITELIST", "WHITELIST",
                String.valueOf(saved.getId()), "导入患者白名单：" + saved.getRealNameMasked(), "SUCCESS");
        return saved;
    }

    @Transactional
    public WhitelistEntry submitStaffApplication(Long adminId, Role targetRole, String realName, String idCard, String licenseNo) {
        if (targetRole == Role.PATIENT) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_ROLE", "专业人员申请不可为患者角色");
        }
        if (licenseNo == null || licenseNo.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_LICENSE", "专业人员须提供执业证或在职证明编号");
        }
        WhitelistEntry entry = new WhitelistEntry();
        entry.setEntryType("STAFF");
        entry.setTargetRole(targetRole);
        entry.setRealNameEncrypted(cryptoService.encrypt(realName.trim()));
        entry.setRealNameMasked(cryptoService.maskName(realName.trim()));
        entry.setIdCardHash(cryptoService.sha256Hex(idCard.trim().toUpperCase()));
        entry.setLicenseNo(licenseNo.trim());
        entry.setStatus("PENDING_FIRST");
        WhitelistEntry saved = whitelistRepository.save(entry);
        auditLogService.record(adminId, "ADMIN", "SUBMIT_STAFF_WHITELIST", "WHITELIST",
                String.valueOf(saved.getId()), "提交专业人员白名单申请：" + targetRole + "/" + saved.getRealNameMasked(), "SUCCESS");
        return saved;
    }

    @Transactional
    public WhitelistEntry firstReview(Long reviewerId, Long entryId, boolean approved, String comment) {
        WhitelistEntry entry = getEntry(entryId);
        if (!"PENDING_FIRST".equals(entry.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "仅待初审记录可执行初审");
        }
        entry.setFirstReviewerId(reviewerId);
        entry.setReviewComment(comment);
        entry.setStatus(approved ? "PENDING_SECOND" : "REVOKED");
        entry.setUpdatedAt(LocalDateTime.now());
        WhitelistEntry saved = whitelistRepository.save(entry);
        auditLogService.record(reviewerId, "ADMIN", "WHITELIST_FIRST_REVIEW", "WHITELIST",
                String.valueOf(entryId), "初审结果=" + saved.getStatus() + "，备注=" + comment, "SUCCESS");
        return saved;
    }

    @Transactional
    public WhitelistEntry secondReview(Long reviewerId, Long entryId, boolean approved, String comment) {
        WhitelistEntry entry = getEntry(entryId);
        if (!"PENDING_SECOND".equals(entry.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS", "必须先通过初审才可执行信息科负责人复审");
        }
        entry.setSecondReviewerId(reviewerId);
        entry.setReviewComment(comment);
        entry.setStatus(approved ? "APPROVED" : "REVOKED");
        entry.setUpdatedAt(LocalDateTime.now());
        WhitelistEntry saved = whitelistRepository.save(entry);
        auditLogService.record(reviewerId, "ADMIN", "WHITELIST_SECOND_REVIEW", "WHITELIST",
                String.valueOf(entryId), "复审结果=" + saved.getStatus() + "，备注=" + comment, "SUCCESS");
        return saved;
    }

    @Transactional
    public WhitelistEntry revokeOrFreeze(Long adminId, Long entryId, boolean violation, String reason) {
        WhitelistEntry entry = getEntry(entryId);
        LocalDateTime now = LocalDateTime.now();
        entry.setStatus(violation ? "FROZEN" : "REVOKED");
        entry.setReviewComment(reason);
        if (violation) {
            entry.setFrozenUntil(now.plusDays(90));
        }
        entry.setUpdatedAt(now);
        WhitelistEntry saved = whitelistRepository.save(entry);

        userRepository.findAll().stream()
                .filter(u -> entry.getIdCardHash().equals(u.getIdCardHash()))
                .forEach(u -> {
                    u.setStatus(violation ? "FROZEN" : "REVOKED");
                    if (violation) {
                        u.setFrozenUntil(now.plusDays(90));
                    }
                    userRepository.save(u);
                });

        auditLogService.record(adminId, "ADMIN", violation ? "WHITELIST_VIOLATION_FREEZE" : "WHITELIST_REVOKE",
                "WHITELIST", String.valueOf(entryId),
                (violation ? "违规移出白名单并冻结90天：" : "主动注销白名单：") + reason, "SUCCESS");
        return saved;
    }

    public List<Map<String, Object>> listAllMasked() {
        return whitelistRepository.findAllByOrderByCreatedAtDesc().stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("entryType", e.getEntryType());
            m.put("targetRole", e.getTargetRole().name());
            m.put("realNameMasked", e.getRealNameMasked());
            m.put("licenseNo", e.getLicenseNo());
            m.put("status", e.getStatus());
            m.put("reviewComment", e.getReviewComment());
            m.put("frozenUntil", e.getFrozenUntil());
            m.put("createdAt", e.getCreatedAt());
            return m;
        }).toList();
    }

    private WhitelistEntry getEntry(Long entryId) {
        return whitelistRepository.findById(entryId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "WHITELIST_NOT_FOUND", "白名单记录不存在"));
    }
}
