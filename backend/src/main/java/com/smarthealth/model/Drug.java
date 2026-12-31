package com.smarthealth.model;

import jakarta.persistence.*;

@Entity
@Table(name = "drugs")
public class Drug {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "drug_code", nullable = false, unique = true, length = 64)
    private String drugCode;

    @Column(name = "drug_name", nullable = false, length = 128)
    private String drugName;

    @Column(nullable = false, length = 128)
    private String specification;

    @Column(nullable = false, length = 32)
    private String category;

    @Column(name = "online_transfer_allowed", nullable = false)
    private boolean onlineTransferAllowed = true;

    @Column(name = "max_daily_dose", nullable = false)
    private int maxDailyDose = 3;

    @Column(name = "active_ingredient", nullable = false, length = 128)
    private String activeIngredient;

    @Column(name = "allergy_tag", length = 64)
    private String allergyTag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDrugCode() { return drugCode; }
    public void setDrugCode(String drugCode) { this.drugCode = drugCode; }
    public String getDrugName() { return drugName; }
    public void setDrugName(String drugName) { this.drugName = drugName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public boolean isOnlineTransferAllowed() { return onlineTransferAllowed; }
    public void setOnlineTransferAllowed(boolean onlineTransferAllowed) { this.onlineTransferAllowed = onlineTransferAllowed; }
    public int getMaxDailyDose() { return maxDailyDose; }
    public void setMaxDailyDose(int maxDailyDose) { this.maxDailyDose = maxDailyDose; }
    public String getActiveIngredient() { return activeIngredient; }
    public void setActiveIngredient(String activeIngredient) { this.activeIngredient = activeIngredient; }
    public String getAllergyTag() { return allergyTag; }
    public void setAllergyTag(String allergyTag) { this.allergyTag = allergyTag; }
}
