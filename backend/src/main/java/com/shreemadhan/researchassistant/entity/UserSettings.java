package com.shreemadhan.researchassistant.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Preferences of a user (one row per user). */
@Entity
@Table(name = "user_settings")
public class UserSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(length = 2000)
    private String researchInterests;

    @Column(length = 2000)
    private String preferredTopics;

    private boolean notificationsEnabled = true;

    /** Generate a reminder this many hours before a deadline. */
    private int reminderHoursBefore = 24;

    /** When false the agent uses the offline heuristic analyser instead of Gemini. */
    private boolean aiEnabled = true;

    @Column(length = 100)
    private String aiModel;

    private int maxPapersPerRun = 5;

    private boolean weeklyReportEnabled = true;

    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() { updatedAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getResearchInterests() { return researchInterests; }
    public void setResearchInterests(String researchInterests) { this.researchInterests = researchInterests; }
    public String getPreferredTopics() { return preferredTopics; }
    public void setPreferredTopics(String preferredTopics) { this.preferredTopics = preferredTopics; }
    public boolean isNotificationsEnabled() { return notificationsEnabled; }
    public void setNotificationsEnabled(boolean notificationsEnabled) { this.notificationsEnabled = notificationsEnabled; }
    public int getReminderHoursBefore() { return reminderHoursBefore; }
    public void setReminderHoursBefore(int reminderHoursBefore) { this.reminderHoursBefore = reminderHoursBefore; }
    public boolean isAiEnabled() { return aiEnabled; }
    public void setAiEnabled(boolean aiEnabled) { this.aiEnabled = aiEnabled; }
    public String getAiModel() { return aiModel; }
    public void setAiModel(String aiModel) { this.aiModel = aiModel; }
    public int getMaxPapersPerRun() { return maxPapersPerRun; }
    public void setMaxPapersPerRun(int maxPapersPerRun) { this.maxPapersPerRun = maxPapersPerRun; }
    public boolean isWeeklyReportEnabled() { return weeklyReportEnabled; }
    public void setWeeklyReportEnabled(boolean weeklyReportEnabled) { this.weeklyReportEnabled = weeklyReportEnabled; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
