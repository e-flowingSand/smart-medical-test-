package com.smarthealth.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 64)
    private String username;

    @Column(name = "phone_encrypted", nullable = false, length = 256)
    private String phoneEncrypted;

    @Column(name = "phone_hash", nullable = false, unique = true, length = 64)
    private String phoneHash;

    @Column(name = "phone_masked", nullable = false, length = 32)
    private String phoneMasked;

    @Column(name = "password_hash", length = 128)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Role role;

    @Column(length = 64)
    private String department;

    @Column(name = "real_name_encrypted", length = 256)
    private String realNameEncrypted;

    @Column(name = "real_name_masked", length = 64)
    private String realNameMasked;

    @Column(name = "id_card_encrypted", length = 256)
    private String idCardEncrypted;

    @Column(name = "id_card_hash", length = 64)
    private String idCardHash;

    @Column(name = "id_card_masked", length = 32)
    private String idCardMasked;

    @Column(nullable = false)
    private boolean verified = false;

    @Column(name = "verify_fail_count", nullable = false)
    private int verifyFailCount = 0;

    @Column(name = "verify_locked_until")
    private LocalDateTime verifyLockedUntil;

    @Column(nullable = false, length = 32)
    private String status = "ACTIVE";

    @Column(name = "frozen_until")
    private LocalDateTime frozenUntil;

    @Column(name = "no_show_count", nullable = false)
    private int noShowCount = 0;

    @Column(name = "booking_locked_until")
    private LocalDateTime bookingLockedUntil;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPhoneEncrypted() { return phoneEncrypted; }
    public void setPhoneEncrypted(String phoneEncrypted) { this.phoneEncrypted = phoneEncrypted; }
    public String getPhoneHash() { return phoneHash; }
    public void setPhoneHash(String phoneHash) { this.phoneHash = phoneHash; }
    public String getPhoneMasked() { return phoneMasked; }
    public void setPhoneMasked(String phoneMasked) { this.phoneMasked = phoneMasked; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getRealNameEncrypted() { return realNameEncrypted; }
    public void setRealNameEncrypted(String realNameEncrypted) { this.realNameEncrypted = realNameEncrypted; }
    public String getRealNameMasked() { return realNameMasked; }
    public void setRealNameMasked(String realNameMasked) { this.realNameMasked = realNameMasked; }
    public String getIdCardEncrypted() { return idCardEncrypted; }
    public void setIdCardEncrypted(String idCardEncrypted) { this.idCardEncrypted = idCardEncrypted; }
    public String getIdCardHash() { return idCardHash; }
    public void setIdCardHash(String idCardHash) { this.idCardHash = idCardHash; }
    public String getIdCardMasked() { return idCardMasked; }
    public void setIdCardMasked(String idCardMasked) { this.idCardMasked = idCardMasked; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public int getVerifyFailCount() { return verifyFailCount; }
    public void setVerifyFailCount(int verifyFailCount) { this.verifyFailCount = verifyFailCount; }
    public LocalDateTime getVerifyLockedUntil() { return verifyLockedUntil; }
    public void setVerifyLockedUntil(LocalDateTime verifyLockedUntil) { this.verifyLockedUntil = verifyLockedUntil; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getFrozenUntil() { return frozenUntil; }
    public void setFrozenUntil(LocalDateTime frozenUntil) { this.frozenUntil = frozenUntil; }
    public int getNoShowCount() { return noShowCount; }
    public void setNoShowCount(int noShowCount) { this.noShowCount = noShowCount; }
    public LocalDateTime getBookingLockedUntil() { return bookingLockedUntil; }
    public void setBookingLockedUntil(LocalDateTime bookingLockedUntil) { this.bookingLockedUntil = bookingLockedUntil; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
