package com.shreemadhan.researchassistant.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import com.shreemadhan.researchassistant.dto.Dtos;
import com.shreemadhan.researchassistant.dto.Dtos.ReportDto;
import com.shreemadhan.researchassistant.entity.*;
import com.shreemadhan.researchassistant.exception.ApiException;
import com.shreemadhan.researchassistant.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/** Builds research reports (Markdown text) and exports them to PDF. */
@Service
public class ReportService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    private final ResearchReportRepository reportRepository;
    private final ResearchPaperRepository paperRepository;
    private final PaperAnalysisRepository analysisRepository;
    private final ResearchNoteRepository noteRepository;
    private final AgentExecutionRepository executionRepository;
    private final StudyTaskRepository taskRepository;

    public ReportService(ResearchReportRepository reportRepository, ResearchPaperRepository paperRepository,
                         PaperAnalysisRepository analysisRepository, ResearchNoteRepository noteRepository,
                         AgentExecutionRepository executionRepository, StudyTaskRepository taskRepository) {
        this.reportRepository = reportRepository;
        this.paperRepository = paperRepository;
        this.analysisRepository = analysisRepository;
        this.noteRepository = noteRepository;
        this.executionRepository = executionRepository;
        this.taskRepository = taskRepository;
    }

    public List<ReportDto> list() {
        return reportRepository.findAllByOrderByCreatedAtDesc().stream().map(ReportDto::from).toList();
    }

    public ReportDto get(Long id) {
        return ReportDto.from(find(id));
    }

    @Transactional
    public void delete(Long id) {
        reportRepository.delete(find(id));
    }

    // -------------------------------------------------------------- weekly

    @Transactional
    public ReportDto generateWeekly(int days) {
        int d = Math.max(1, Math.min(days, 90));
        LocalDateTime since = LocalDateTime.now().minusDays(d);
        List<ResearchPaper> papers = paperRepository.findBySavedAtAfterOrderBySavedAtDesc(since);
        List<PaperAnalysis> analyses = analysisRepository.findByCreatedAtAfterOrderByCreatedAtDesc(since);
        long notes = noteRepository.countByCreatedAtAfter(since);
        long runs = executionRepository.countByStartedAtAfter(since);
        List<StudyTask> upcoming = taskRepository.findByCompletedFalseAndDueDateBetweenOrderByDueDateAsc(
                LocalDateTime.now(), LocalDateTime.now().plusDays(14));

        LocalDate start = since.toLocalDate();
        LocalDate end = LocalDate.now();
        StringBuilder md = new StringBuilder();
        md.append("# Weekly Research Report\n\n");
        md.append("Period: ").append(start.format(DAY)).append(" - ").append(end.format(DAY)).append("\n");
        md.append("Generated: ").append(LocalDateTime.now().format(DAY_TIME)).append("\n\n");
        md.append("## Overview\n");
        md.append("- New papers added: ").append(papers.size()).append("\n");
        md.append("- Papers analysed: ").append(analyses.size()).append("\n");
        md.append("- Notes created: ").append(notes).append("\n");
        md.append("- Agent runs: ").append(runs).append("\n\n");
        appendPapers(md, papers);
        appendAnalyses(md, analyses);
        appendKeywords(md, analyses);
        md.append("## Upcoming deadlines (next 14 days)\n");
        if (upcoming.isEmpty()) md.append("- No upcoming deadlines.\n");
        for (StudyTask t : upcoming) {
            md.append("- ").append(t.getDueDate().format(DAY_TIME)).append(" - ").append(t.getTitle())
                    .append(" (").append(t.getTaskType()).append(", ").append(t.getPriority()).append(")\n");
        }

        ResearchReport r = new ResearchReport();
        r.setTitle("Weekly Research Report " + start.format(DAY) + " - " + end.format(DAY));
        r.setReportType("WEEKLY");
        r.setPeriodStart(start);
        r.setPeriodEnd(end);
        r.setContent(md.toString());
        r.setNewPapersCount(papers.size());
        r.setAnalysedPapersCount(analyses.size());
        r.setNotesCount((int) notes);
        return ReportDto.from(reportRepository.save(r));
    }

    // ----------------------------------------------------------- agent run

    /** Step 9 of the agent workflow. */
    @Transactional
    public ResearchReport generateForExecution(Long executionId, ResearchTopic topic, List<Long> savedPaperIds,
                                               int found, int skipped, int notesCreated, List<String> warnings) {
        AgentExecution exec = executionRepository.findById(executionId)
                .orElseThrow(() -> ApiException.notFound("Execution", executionId));
        List<ResearchPaper> papers = savedPaperIds.isEmpty() ? List.of() : paperRepository.findByIdIn(savedPaperIds);
        List<PaperAnalysis> analyses = papers.stream()
                .map(p -> analysisRepository.findByPaperId(p.getId()).orElse(null))
                .filter(Objects::nonNull).toList();

        String topicName = topic == null ? exec.getTopicName() : topic.getName();
        StringBuilder md = new StringBuilder();
        md.append("# Research Report: ").append(topicName).append("\n\n");
        md.append("Agent run #").append(executionId).append(" (").append(exec.getTriggerType()).append(" trigger)\n");
        md.append("Generated: ").append(LocalDateTime.now().format(DAY_TIME)).append("\n\n");
        md.append("## Overview\n");
        md.append("- Papers found on arXiv: ").append(found).append("\n");
        md.append("- Duplicates skipped: ").append(skipped).append("\n");
        md.append("- New papers saved: ").append(papers.size()).append("\n");
        md.append("- Papers analysed: ").append(analyses.size()).append("\n");
        md.append("- Notes generated: ").append(notesCreated).append("\n\n");
        appendPapers(md, papers);
        appendAnalyses(md, analyses);
        appendKeywords(md, analyses);
        if (!warnings.isEmpty()) {
            md.append("## Warnings during this run\n");
            warnings.stream().limit(20).forEach(w -> md.append("- ").append(w).append("\n"));
        }

        ResearchReport r = new ResearchReport();
        String title = "Agent Report: " + topicName + " (" + LocalDate.now().format(DAY) + ")";
        r.setTitle(title.length() > 300 ? title.substring(0, 300) : title);
        r.setReportType("AGENT_RUN");
        r.setPeriodStart(LocalDate.now());
        r.setPeriodEnd(LocalDate.now());
        r.setContent(md.toString());
        r.setNewPapersCount(papers.size());
        r.setAnalysedPapersCount(analyses.size());
        r.setNotesCount(notesCreated);
        r.setExecution(exec);
        r.setTopic(topic);
        return reportRepository.save(r);
    }

    private void appendPapers(StringBuilder md, List<ResearchPaper> papers) {
        md.append("## Newly discovered papers\n");
        if (papers.isEmpty()) md.append("- No new papers in this period.\n");
        for (ResearchPaper p : papers) {
            md.append("- **").append(p.getTitle()).append("**");
            if (p.getAuthors() != null && !p.getAuthors().isBlank()) md.append(" - ").append(shortAuthors(p.getAuthors()));
            if (p.getPublishedDate() != null) md.append(" (").append(p.getPublishedDate().format(DAY)).append(")");
            if (p.getPrimaryCategory() != null) md.append(" [").append(p.getPrimaryCategory()).append("]");
            md.append("\n");
        }
        md.append("\n");
    }

    private void appendAnalyses(StringBuilder md, List<PaperAnalysis> analyses) {
        md.append("## Analysed papers and key findings\n");
        if (analyses.isEmpty()) md.append("- No papers were analysed in this period.\n\n");
        for (PaperAnalysis a : analyses) {
            md.append("### ").append(a.getPaper().getTitle()).append("\n");
            md.append("Summary: ").append(a.getSummary()).append("\n");
            md.append("Key findings:\n").append(asBullets(a.getFindings())).append("\n");
            md.append("Limitations:\n").append(asBullets(a.getLimitations())).append("\n");
            md.append("Analysed by: ").append(a.getAnalysedBy()).append("\n\n");
        }
    }

    private void appendKeywords(StringBuilder md, List<PaperAnalysis> analyses) {
        Map<String, Long> counts = analyses.stream()
                .flatMap(a -> Dtos.splitKeywords(a.getKeywords()).stream())
                .map(k -> k.toLowerCase(Locale.ROOT))
                .collect(Collectors.groupingBy(k -> k, Collectors.counting()));
        md.append("## Top keywords\n");
        if (counts.isEmpty()) md.append("- None yet.\n");
        counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(10)
                .forEach(e -> md.append("- ").append(e.getKey()).append(" (").append(e.getValue()).append(")\n"));
        md.append("\n");
    }

    private static String asBullets(String text) {
        if (text == null || text.isBlank()) return "- Not stated.\n";
        StringBuilder sb = new StringBuilder();
        for (String line : text.split("\n")) {
            String l = line.trim();
            if (l.isEmpty()) continue;
            sb.append(l.startsWith("- ") ? l : "- " + l).append("\n");
        }
        return sb.toString();
    }

    private static String shortAuthors(String authors) {
        String[] parts = authors.split(",");
        return parts.length > 3 ? parts[0].trim() + ", " + parts[1].trim() + " et al." : authors;
    }

    // ----------------------------------------------------------------- PDF

    /** Turns the Markdown report into a simple, clean PDF using OpenPDF. */
    public byte[] toPdf(Long id) {
        ResearchReport r = find(id);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 50, 50, 50, 50);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Color accent = new Color(67, 56, 202);
            Font h1 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, accent);
            Font h2 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, accent);
            Font h3 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.DARK_GRAY);
            Font body = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

            for (String raw : r.getContent().split("\n")) {
                String line = raw.replace("**", "");
                Paragraph p;
                if (line.startsWith("# ")) {
                    p = new Paragraph(line.substring(2), h1);
                    p.setSpacingAfter(8);
                } else if (line.startsWith("## ")) {
                    p = new Paragraph(line.substring(3), h2);
                    p.setSpacingBefore(10);
                    p.setSpacingAfter(4);
                } else if (line.startsWith("### ")) {
                    p = new Paragraph(line.substring(4), h3);
                    p.setSpacingBefore(6);
                } else if (line.startsWith("- ")) {
                    p = new Paragraph("• " + line.substring(2), body);
                    p.setIndentationLeft(12);
                } else if (line.isBlank()) {
                    p = new Paragraph(" ", body);
                } else {
                    p = new Paragraph(line, body);
                }
                doc.add(p);
            }
            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not create PDF", e);
        }
        return out.toByteArray();
    }

    private ResearchReport find(Long id) {
        return reportRepository.findById(id).orElseThrow(() -> ApiException.notFound("Report", id));
    }
}
