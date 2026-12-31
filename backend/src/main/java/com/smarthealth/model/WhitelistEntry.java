package com.smarthealth.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "whitelist_entries")
public class WhitelistEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entry_type", nullable = false, length = 16)
    private String entryType;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_role", nullable = false, length = 32)
    private Role targetRole;

    @Column(name = "real_name_encrypted", nullable = false, length = 256)
    private String realNameEncrypted;

    @Column(name = "real_name_masked", nullable = false, length = 64)
    private String realNameMasked;

    @Column(name = "id_card_hash", nullable = false, length = 64)
    private String idCardHash;

    @Column(name = "license_no", length = 64)
    private String licenseNo;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "first_reviewer_id")
    private Long firstReviewerId;

    @Column(name = "second_reviewer_id")
    private Long secondReviewerId;

    @Column(name = "review_comment", length = 256)
    private String reviewComment;

    @Column(name = "frozen_until")
    private LocalDateTime frozenUntil;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEntryType() { return entryType; }
    public void setEntryType(String entryType) { this.entryType = entryType; }
    public Role getTargetRole() { return targetRole; }
    public void setTargetRole(Role targetRole) { this.targetRole = targetRole; }
    public String getRealNameEncrypted() { return realNameEncrypted; }
    public void setRealNameEncrypted(String realNameEncrypted) { this.realNameEncrypted = realNameEncrypted; }
    public String getRealNameMasked() { return realNameMasked; }
    public void setRealNameMasked(String realNameMasked) { this.realNameMasked = realNameMasked; }
    public String getIdCardHash() { return idCardHash; }
    public void setIdCardHash(String idCardHash) { this.idCardHash = idCardHash; }
    public String getLicenseNo() { return licenseNo; }
    public void setLicenseNo(String licenseNo) { this.licenseNo = licenseNo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getFirstReviewerId() { return firstReviewerId; }
    public void setFirstReviewerId(Long firstReviewerId) { this.firstReviewerId = firstReviewerId; }
    public Long getSecondReviewerId() { return secondReviewerId; }
    public void setSecondReviewerId(Long secondReviewerId) { this.secondReviewerId = secondReviewerId; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public LocalDateTime getFrozenUntil() { return frozenUntil; }
    public void setFrozenUntil(LocalDateTime frozenUntil) { this.frozenUntil = frozenUntil; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
