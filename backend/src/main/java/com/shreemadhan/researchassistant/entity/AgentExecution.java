package com.shreemadhan.researchassistant.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** One run of the autonomous agent, from trigger to result. */
@Entity
@Table(name = "agent_executions")
public class AgentExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "topic_id")
    private ResearchTopic topic;

    /** Copy of the topic text at run time (kept even if the topic is deleted later). */
    @Column(nullable = false, length = 200)
    private String topicName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TriggerType triggerType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ExecutionStatus status = ExecutionStatus.PENDING;

    /** The plan: "Step name::tool|Step name::tool|..." */
    @Column(length = 2000)
    private String plan;

    @Column(length = 200)
    private String currentStep;

    private int completedSteps;
    private int totalSteps;

    private int papersFound;
    private int papersSaved;
    private int papersSkipped;
    private int papersAnalysed;
    private int notesCreated;
    private int warnings;

    @Column(length = 2000)
    private String errorMessage;

    private Long reportId;

    @Column(length = 500)
    private String tracePath;

    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ResearchTopic getTopic() { return topic; }
    public void setTopic(ResearchTopic topic) { this.topic = topic; }
    public String getTopicName() { return topicName; }
    public void setTopicName(String topicName) { this.topicName = topicName; }
    public TriggerType getTriggerType() { return triggerType; }
    public void setTriggerType(TriggerType triggerType) { this.triggerType = triggerType; }
    public ExecutionStatus getStatus() { return status; }
    public void setStatus(ExecutionStatus status) { this.status = status; }
    public String getPlan() { return plan; }
    public void setPlan(String plan) { this.plan = plan; }
    public String getCurrentStep() { return currentStep; }
    public void setCurrentStep(String currentStep) { this.currentStep = currentStep; }
    public int getCompletedSteps() { return completedSteps; }
    public void setCompletedSteps(int completedSteps) { this.completedSteps = completedSteps; }
    public int getTotalSteps() { return totalSteps; }
    public void setTotalSteps(int totalSteps) { this.totalSteps = totalSteps; }
    public int getPapersFound() { return papersFound; }
    public void setPapersFound(int papersFound) { this.papersFound = papersFound; }
    public int getPapersSaved() { return papersSaved; }
    public void setPapersSaved(int papersSaved) { this.papersSaved = papersSaved; }
    public int getPapersSkipped() { return papersSkipped; }
    public void setPapersSkipped(int papersSkipped) { this.papersSkipped = papersSkipped; }
    public int getPapersAnalysed() { return papersAnalysed; }
    public void setPapersAnalysed(int papersAnalysed) { this.papersAnalysed = papersAnalysed; }
    public int getNotesCreated() { return notesCreated; }
    public void setNotesCreated(int notesCreated) { this.notesCreated = notesCreated; }
    public int getWarnings() { return warnings; }
    public void setWarnings(int warnings) { this.warnings = warnings; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public String getTracePath() { return tracePath; }
    public void setTracePath(String tracePath) { this.tracePath = tracePath; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
    public void setFinishedAt(LocalDateTime finishedAt) { this.finishedAt = finishedAt; }
}
