package com.smarthealth.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "prescription_verifications")
public class PrescriptionVerification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "prescription_id")
    private Long prescriptionId;

    @Column(name = "rx_code", nullable = false, length = 64)
    private String rxCode;

    @Column(name = "pharmacy_staff_id", nullable = false)
    private Long pharmacyStaffId;

    @Column(name = "verified_passed", nullable = false)
    private boolean verifiedPassed;

    @Column(name = "failure_reason", length = 64)
    private String failureReason;

    @Column(name = "submitted_trace_codes", length = 1000)
    private String submittedTraceCodes;

    @Column(name = "verified_at", nullable = false)
    private LocalDateTime verifiedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(Long prescriptionId) { this.prescriptionId = prescriptionId; }
    public String getRxCode() { return rxCode; }
    public void setRxCode(String rxCode) { this.rxCode = rxCode; }
    public Long getPharmacyStaffId() { return pharmacyStaffId; }
    public void setPharmacyStaffId(Long pharmacyStaffId) { this.pharmacyStaffId = pharmacyStaffId; }
    public boolean isVerifiedPassed() { return verifiedPassed; }
    public void setVerifiedPassed(boolean verifiedPassed) { this.verifiedPassed = verifiedPassed; }
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
    public String getSubmittedTraceCodes() { return submittedTraceCodes; }
    public void setSubmittedTraceCodes(String submittedTraceCodes) { this.submittedTraceCodes = submittedTraceCodes; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
}
