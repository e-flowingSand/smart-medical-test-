package com.smarthealth.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_consultation_logs")
public class AiConsultationLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "consultation_id")
    private Long consultationId;

    @Column(name = "session_id", nullable = false, length = 64)
    private String sessionId;

    @Column(nullable = false, length = 32)
    private String scene;

    @Column(name = "round_no", nullable = false)
    private int roundNo = 1;

    @Column(name = "masked_prompt", nullable = false, columnDefinition = "LONGTEXT")
    private String maskedPrompt;

    @Column(name = "ai_response", nullable = false, columnDefinition = "LONGTEXT")
    private String aiResponse;

    @Column(nullable = false)
    private boolean intercepted = false;

    @Column(name = "intercept_reason", length = 256)
    private String interceptReason;

    @Column(name = "disclaimer_accepted", nullable = false)
    private boolean disclaimerAccepted = true;

    @Column(name = "model_used", nullable = false, length = 64)
    private String modelUsed;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getConsultationId() { return consultationId; }
    public void setConsultationId(Long consultationId) { this.consultationId = consultationId; }
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public String getScene() { return scene; }
    public void setScene(String scene) { this.scene = scene; }
    public int getRoundNo() { return roundNo; }
    public void setRoundNo(int roundNo) { this.roundNo = roundNo; }
    public String getMaskedPrompt() { return maskedPrompt; }
    public void setMaskedPrompt(String maskedPrompt) { this.maskedPrompt = maskedPrompt; }
    public String getAiResponse() { return aiResponse; }
    public void setAiResponse(String aiResponse) { this.aiResponse = aiResponse; }
    public boolean isIntercepted() { return intercepted; }
    public void setIntercepted(boolean intercepted) { this.intercepted = intercepted; }
    public String getInterceptReason() { return interceptReason; }
    public void setInterceptReason(String interceptReason) { this.interceptReason = interceptReason; }
    public boolean isDisclaimerAccepted() { return disclaimerAccepted; }
    public void setDisclaimerAccepted(boolean disclaimerAccepted) { this.disclaimerAccepted = disclaimerAccepted; }
    public String getModelUsed() { return modelUsed; }
    public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
