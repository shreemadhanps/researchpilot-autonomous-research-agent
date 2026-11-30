package com.shreemadhan.researchassistant.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Audit trail: one row per action / tool call.
 * Rows are only ever inserted, never updated or deleted by the application.
 */
@Entity
@Table(name = "agent_action_logs")
public class AgentActionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null when the action was not part of an agent run (e.g. a manual PDF upload). */
    @ManyToOne
    @JoinColumn(name = "execution_id")
    private AgentExecution execution;

    private Integer stepNumber;

    @Column(length = 100)
    private String stepName;

    @Column(length = 100)
    private String toolName;

    @Column(length = 1000)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LogStatus status;

    @Column(length = 4000)
    private String message;

    private int attempt;

    private long durationMs;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public AgentExecution getExecution() { return execution; }
    public void setExecution(AgentExecution execution) { this.execution = execution; }
    public Integer getStepNumber() { return stepNumber; }
    public void setStepNumber(Integer stepNumber) { this.stepNumber = stepNumber; }
    public String getStepName() { return stepName; }
    public void setStepName(String stepName) { this.stepName = stepName; }
    public String getToolName() { return toolName; }
    public void setToolName(String toolName) { this.toolName = toolName; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public LogStatus getStatus() { return status; }
    public void setStatus(LogStatus status) { this.status = status; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public int getAttempt() { return attempt; }
    public void setAttempt(int attempt) { this.attempt = attempt; }
    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
