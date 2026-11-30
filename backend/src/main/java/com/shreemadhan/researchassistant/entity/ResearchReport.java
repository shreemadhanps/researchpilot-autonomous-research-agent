package com.shreemadhan.researchassistant.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A generated research report (weekly, or for one agent run). Content is simple Markdown. */
@Entity
@Table(name = "research_reports")
public class ResearchReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 300)
    private String title;

    /** WEEKLY or AGENT_RUN */
    @Column(nullable = false, length = 20)
    private String reportType;

    private LocalDate periodStart;
    private LocalDate periodEnd;

    @Lob
    private String content;

    private int newPapersCount;
    private int analysedPapersCount;
    private int notesCount;

    @ManyToOne
    @JoinColumn(name = "execution_id")
    private AgentExecution execution;

    @ManyToOne
    @JoinColumn(name = "topic_id")
    private ResearchTopic topic;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getReportType() { return reportType; }
    public void setReportType(String reportType) { this.reportType = reportType; }
    public LocalDate getPeriodStart() { return periodStart; }
    public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }
    public LocalDate getPeriodEnd() { return periodEnd; }
    public void setPeriodEnd(LocalDate periodEnd) { this.periodEnd = periodEnd; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public int getNewPapersCount() { return newPapersCount; }
    public void setNewPapersCount(int newPapersCount) { this.newPapersCount = newPapersCount; }
    public int getAnalysedPapersCount() { return analysedPapersCount; }
    public void setAnalysedPapersCount(int analysedPapersCount) { this.analysedPapersCount = analysedPapersCount; }
    public int getNotesCount() { return notesCount; }
    public void setNotesCount(int notesCount) { this.notesCount = notesCount; }
    public AgentExecution getExecution() { return execution; }
    public void setExecution(AgentExecution execution) { this.execution = execution; }
    public ResearchTopic getTopic() { return topic; }
    public void setTopic(ResearchTopic topic) { this.topic = topic; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
