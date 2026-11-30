package com.shreemadhan.researchassistant.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A research paper discovered on arXiv or uploaded as a PDF. */
@Entity
@Table(name = "research_papers")
public class ResearchPaper {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** arXiv id without version (e.g. 2401.01234) or "upload-<hash>". UNIQUE = no duplicates. */
    @Column(nullable = false, unique = true, length = 100)
    private String externalId;

    @Column(nullable = false, length = 1000)
    private String title;

    /** Lower-case letters/digits of the title, used as a second duplicate check. */
    @Column(length = 1000)
    private String titleKey;

    @Column(length = 4000)
    private String authors;

    @Lob
    private String abstractText;

    private LocalDate publishedDate;

    @Column(length = 500)
    private String pdfUrl;

    @Column(length = 500)
    private String absUrl;

    /** Category given by arXiv, e.g. cs.AI */
    @Column(length = 100)
    private String primaryCategory;

    /** Category chosen by the user in the library. */
    @Column(length = 100)
    private String userCategory;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaperSource source = PaperSource.ARXIV;

    private boolean analysed = false;

    @ManyToOne
    @JoinColumn(name = "topic_id")
    private ResearchTopic topic;

    private LocalDateTime savedAt;

    @PrePersist
    void onCreate() {
        if (savedAt == null) savedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getTitleKey() { return titleKey; }
    public void setTitleKey(String titleKey) { this.titleKey = titleKey; }
    public String getAuthors() { return authors; }
    public void setAuthors(String authors) { this.authors = authors; }
    public String getAbstractText() { return abstractText; }
    public void setAbstractText(String abstractText) { this.abstractText = abstractText; }
    public LocalDate getPublishedDate() { return publishedDate; }
    public void setPublishedDate(LocalDate publishedDate) { this.publishedDate = publishedDate; }
    public String getPdfUrl() { return pdfUrl; }
    public void setPdfUrl(String pdfUrl) { this.pdfUrl = pdfUrl; }
    public String getAbsUrl() { return absUrl; }
    public void setAbsUrl(String absUrl) { this.absUrl = absUrl; }
    public String getPrimaryCategory() { return primaryCategory; }
    public void setPrimaryCategory(String primaryCategory) { this.primaryCategory = primaryCategory; }
    public String getUserCategory() { return userCategory; }
    public void setUserCategory(String userCategory) { this.userCategory = userCategory; }
    public PaperSource getSource() { return source; }
    public void setSource(PaperSource source) { this.source = source; }
    public boolean isAnalysed() { return analysed; }
    public void setAnalysed(boolean analysed) { this.analysed = analysed; }
    public ResearchTopic getTopic() { return topic; }
    public void setTopic(ResearchTopic topic) { this.topic = topic; }
    public LocalDateTime getSavedAt() { return savedAt; }
    public void setSavedAt(LocalDateTime savedAt) { this.savedAt = savedAt; }
}
