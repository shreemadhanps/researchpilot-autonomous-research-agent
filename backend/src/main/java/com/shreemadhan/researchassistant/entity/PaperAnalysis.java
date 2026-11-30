package com.shreemadhan.researchassistant.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** AI-generated analysis of one paper (one analysis per paper). */
@Entity
@Table(name = "paper_analyses")
public class PaperAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "paper_id", unique = true)
    private ResearchPaper paper;

    @Lob private String summary;
    @Lob private String objectives;
    @Lob private String methodology;
    @Lob private String findings;
    @Lob private String limitations;

    /** Comma separated keywords. */
    @Column(length = 1000)
    private String keywords;

    /** Which tool produced it: the Gemini model name or "local-heuristic". */
    @Column(length = 100)
    private String analysedBy;

    /** ABSTRACT or FULL_TEXT */
    @Column(length = 20)
    private String basedOn;

    /** How many prompt-injection patterns were found and neutralised in the source text. */
    private int injectionWarnings;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ResearchPaper getPaper() { return paper; }
    public void setPaper(ResearchPaper paper) { this.paper = paper; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getObjectives() { return objectives; }
    public void setObjectives(String objectives) { this.objectives = objectives; }
    public String getMethodology() { return methodology; }
    public void setMethodology(String methodology) { this.methodology = methodology; }
    public String getFindings() { return findings; }
    public void setFindings(String findings) { this.findings = findings; }
    public String getLimitations() { return limitations; }
    public void setLimitations(String limitations) { this.limitations = limitations; }
    public String getKeywords() { return keywords; }
    public void setKeywords(String keywords) { this.keywords = keywords; }
    public String getAnalysedBy() { return analysedBy; }
    public void setAnalysedBy(String analysedBy) { this.analysedBy = analysedBy; }
    public String getBasedOn() { return basedOn; }
    public void setBasedOn(String basedOn) { this.basedOn = basedOn; }
    public int getInjectionWarnings() { return injectionWarnings; }
    public void setInjectionWarnings(int injectionWarnings) { this.injectionWarnings = injectionWarnings; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
