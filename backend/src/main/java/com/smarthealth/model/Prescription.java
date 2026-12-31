package com.smarthealth.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "prescriptions")
public class Prescription {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rx_no", nullable = false, unique = true, length = 64)
    private String rxNo;

    @Column(name = "consultation_id", nullable = false)
    private Long consultationId;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(nullable = false, length = 500)
    private String diagnosis;

    @Column(name = "doctor_confirmed", nullable = false)
    private boolean doctorConfirmed = false;

    @Column(name = "doctor_signature", length = 128)
    private String doctorSignature;

    @Column(name = "pharmacist_id")
    private Long pharmacistId;

    @Column(name = "pharmacist_comment", length = 500)
    private String pharmacistComment;

    @Column(name = "pharmacist_reviewed_at")
    private LocalDateTime pharmacistReviewedAt;

    @Column(name = "rx_code", unique = true, length = 64)
    private String rxCode;

    @Column(name = "rx_signature", length = 128)
    private String rxSignature;

    @Column(name = "watermark_text", length = 256)
    private String watermarkText;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "dispensed_at")
    private LocalDateTime dispensedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRxNo() { return rxNo; }
    public void setRxNo(String rxNo) { this.rxNo = rxNo; }
    public Long getConsultationId() { return consultationId; }
    public void setConsultationId(Long consultationId) { this.consultationId = consultationId; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    public String getDiagnosis() { return diagnosis; }
    public void setDiagnosis(String diagnosis) { this.diagnosis = diagnosis; }
    public boolean isDoctorConfirmed() { return doctorConfirmed; }
    public void setDoctorConfirmed(boolean doctorConfirmed) { this.doctorConfirmed = doctorConfirmed; }
    public String getDoctorSignature() { return doctorSignature; }
    public void setDoctorSignature(String doctorSignature) { this.doctorSignature = doctorSignature; }
    public Long getPharmacistId() { return pharmacistId; }
    public void setPharmacistId(Long pharmacistId) { this.pharmacistId = pharmacistId; }
    public String getPharmacistComment() { return pharmacistComment; }
    public void setPharmacistComment(String pharmacistComment) { this.pharmacistComment = pharmacistComment; }
    public LocalDateTime getPharmacistReviewedAt() { return pharmacistReviewedAt; }
    public void setPharmacistReviewedAt(LocalDateTime pharmacistReviewedAt) { this.pharmacistReviewedAt = pharmacistReviewedAt; }
    public String getRxCode() { return rxCode; }
    public void setRxCode(String rxCode) { this.rxCode = rxCode; }
    public String getRxSignature() { return rxSignature; }
    public void setRxSignature(String rxSignature) { this.rxSignature = rxSignature; }
    public String getWatermarkText() { return watermarkText; }
    public void setWatermarkText(String watermarkText) { this.watermarkText = watermarkText; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public LocalDateTime getDispensedAt() { return dispensedAt; }
    public void setDispensedAt(LocalDateTime dispensedAt) { this.dispensedAt = dispensedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
