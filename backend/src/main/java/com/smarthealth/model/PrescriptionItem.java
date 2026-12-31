package com.smarthealth.model;

import jakarta.persistence.*;

@Entity
@Table(name = "prescription_items")
public class PrescriptionItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "prescription_id", nullable = false)
    private Long prescriptionId;

    @Column(name = "drug_code", nullable = false, length = 64)
    private String drugCode;

    @Column(name = "drug_name", nullable = false, length = 128)
    private String drugName;

    @Column(nullable = false, length = 128)
    private String specification;

    @Column(nullable = false, length = 128)
    private String dosage;

    @Column(name = "daily_dose", nullable = false)
    private int dailyDose = 1;

    @Column(nullable = false, length = 64)
    private String frequency;

    @Column(nullable = false)
    private int days = 3;

    @Column(nullable = false)
    private int quantity = 1;

    @Column(name = "expected_trace_code", nullable = false, length = 64)
    private String expectedTraceCode;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(Long prescriptionId) { this.prescriptionId = prescriptionId; }
    public String getDrugCode() { return drugCode; }
    public void setDrugCode(String drugCode) { this.drugCode = drugCode; }
    public String getDrugName() { return drugName; }
    public void setDrugName(String drugName) { this.drugName = drugName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getDosage() { return dosage; }
    public void setDosage(String dosage) { this.dosage = dosage; }
    public int getDailyDose() { return dailyDose; }
    public void setDailyDose(int dailyDose) { this.dailyDose = dailyDose; }
    public String getFrequency() { return frequency; }
    public void setFrequency(String frequency) { this.frequency = frequency; }
    public int getDays() { return days; }
    public void setDays(int days) { this.days = days; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public String getExpectedTraceCode() { return expectedTraceCode; }
    public void setExpectedTraceCode(String expectedTraceCode) { this.expectedTraceCode = expectedTraceCode; }
}
