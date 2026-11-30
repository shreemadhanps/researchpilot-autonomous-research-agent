package com.shreemadhan.researchassistant.service;

import com.shreemadhan.researchassistant.dto.Dtos.AnalysisDto;
import com.shreemadhan.researchassistant.dto.Dtos.PaperDetailDto;
import com.shreemadhan.researchassistant.dto.Dtos.PaperDto;
import com.shreemadhan.researchassistant.entity.LogStatus;
import com.shreemadhan.researchassistant.entity.PaperAnalysis;
import com.shreemadhan.researchassistant.entity.PaperSource;
import com.shreemadhan.researchassistant.entity.ResearchPaper;
import com.shreemadhan.researchassistant.exception.ApiException;
import com.shreemadhan.researchassistant.exception.ExternalApiException;
import com.shreemadhan.researchassistant.exception.ToolBlockedException;
import com.shreemadhan.researchassistant.integration.PdfTextExtractor;
import com.shreemadhan.researchassistant.repository.PaperAnalysisRepository;
import com.shreemadhan.researchassistant.repository.ResearchPaperRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

/**
 * AI Paper Analysis: PDF upload + text extraction + analysis with Gemini (or the offline fallback).
 */
@Service
public class AnalysisService {

    private final GeminiAnalyzer geminiAnalyzer;
    private final LocalHeuristicAnalyzer localAnalyzer;
    private final PdfTextExtractor pdfTextExtractor;
    private final ResearchPaperRepository paperRepository;
    private final PaperAnalysisRepository analysisRepository;
    private final SettingsService settingsService;
    private final AgentLogService logService;

    public AnalysisService(GeminiAnalyzer geminiAnalyzer, LocalHeuristicAnalyzer localAnalyzer,
                           PdfTextExtractor pdfTextExtractor, ResearchPaperRepository paperRepository,
                           PaperAnalysisRepository analysisRepository, SettingsService settingsService,
                           AgentLogService logService) {
        this.geminiAnalyzer = geminiAnalyzer;
        this.localAnalyzer = localAnalyzer;
        this.pdfTextExtractor = pdfTextExtractor;
        this.paperRepository = paperRepository;
        this.analysisRepository = analysisRepository;
        this.settingsService = settingsService;
        this.logService = logService;
    }

    /**
     * Analyse text for a manual (non-agent) request.
     * Uses Gemini when active; if Gemini fails we fall back to the local analyser and say so.
     */
    public AnalysisResult analyseManually(String title, String text, String basedOn) {
        if (settingsService.geminiActive()) {
            long start = System.currentTimeMillis();
            try {
                AnalysisResult r = geminiAnalyzer.analyse(title, text, basedOn, settingsService.effectiveModel());
                logService.audit("gemini_analysis", "Analyse '" + title + "'", LogStatus.SUCCESS,
                        "Analysis created by " + r.analysedBy() + injectionNote(r), System.currentTimeMillis() - start);
                return r;
            } catch (ExternalApiException | ToolBlockedException e) {
                logService.audit("gemini_analysis", "Analyse '" + title + "'", LogStatus.WARNING,
                        "Gemini failed, using local fallback: " + e.getMessage(), System.currentTimeMillis() - start);
            }
        }
        AnalysisResult r = localAnalyzer.analyse(title, text, basedOn);
        logService.audit("local_analysis", "Analyse '" + title + "'", LogStatus.SUCCESS,
                "Heuristic analysis (no AI)" + injectionNote(r), 0);
        return r;
    }

    /** Creates or replaces the analysis of a paper and marks the paper as analysed. */
    @Transactional
    public PaperAnalysis saveAnalysis(ResearchPaper paper, AnalysisResult r) {
        PaperAnalysis a = analysisRepository.findByPaperId(paper.getId()).orElseGet(PaperAnalysis::new);
        a.setPaper(paper);
        a.setSummary(r.summary());
        a.setObjectives(r.objectives());
        a.setMethodology(r.methodology());
        a.setFindings(r.findings());
        a.setLimitations(r.limitations());
        a.setKeywords(String.join(", ", r.keywords()));
        a.setAnalysedBy(r.analysedBy());
        a.setBasedOn(r.basedOn());
        a.setInjectionWarnings(r.injectionWarnings());
        PaperAnalysis saved = analysisRepository.save(a);
        paper.setAnalysed(true);
        paperRepository.save(paper);
        return saved;
    }

    /** POST /api/analysis/upload - upload a PDF, extract text, analyse, store. */
    @Transactional
    public PaperDetailDto uploadAndAnalyse(MultipartFile file, String title, String category) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("Please choose a PDF file");
        String name = file.getOriginalFilename() == null ? "document.pdf" : file.getOriginalFilename();
        if (!name.toLowerCase().endsWith(".pdf")) throw ApiException.badRequest("Only .pdf files are accepted");

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw ApiException.badRequest("Could not read the uploaded file");
        }

        // duplicate check by file content hash
        String externalId = "upload-" + sha256(bytes).substring(0, 20);
        paperRepository.findByExternalId(externalId).ifPresent(existing -> {
            throw ApiException.conflict("This PDF was already uploaded as paper #" + existing.getId()
                    + " (\"" + existing.getTitle() + "\")");
        });

        long start = System.currentTimeMillis();
        PdfTextExtractor.PdfText pdf = pdfTextExtractor.extract(bytes);
        logService.audit("pdf_text_extractor", "Extract text from " + name, LogStatus.SUCCESS,
                pdf.pages() + " pages, " + pdf.text().length() + " characters", System.currentTimeMillis() - start);

        String finalTitle = firstNonBlank(title, pdf.titleFromMetadata(), name.replaceAll("(?i)\\.pdf$", ""));
        if (finalTitle.length() > 1000) finalTitle = finalTitle.substring(0, 1000);

        ResearchPaper paper = new ResearchPaper();
        paper.setExternalId(externalId);
        paper.setTitle(finalTitle);
        paper.setTitleKey(PaperService.titleKey(finalTitle));
        paper.setAuthors("Uploaded document");
        String text = pdf.text().replaceAll("\\s+", " ").trim();
        paper.setAbstractText(text.length() > 3000 ? text.substring(0, 3000) + "..." : text);
        paper.setSource(PaperSource.UPLOAD);
        paper.setUserCategory(category == null || category.isBlank() ? "Uploaded" : category.trim());
        paper = paperRepository.save(paper);

        AnalysisResult result = analyseManually(finalTitle, pdf.text(), "FULL_TEXT");
        PaperAnalysis analysis = saveAnalysis(paper, result);
        return new PaperDetailDto(PaperDto.from(paper), AnalysisDto.from(analysis), List.of());
    }

    /** POST /api/papers/{id}/analyse - analyse a saved paper's abstract. */
    @Transactional
    public AnalysisDto analyseSavedPaper(Long paperId) {
        ResearchPaper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> ApiException.notFound("Paper", paperId));
        String text = paper.getAbstractText();
        if (text == null || text.isBlank()) throw ApiException.badRequest("This paper has no text to analyse");
        AnalysisResult result = analyseManually(paper.getTitle(), text,
                paper.getSource() == PaperSource.UPLOAD ? "FULL_TEXT" : "ABSTRACT");
        return AnalysisDto.from(saveAnalysis(paper, result));
    }

    public List<AnalysisDto> listAll() {
        return analysisRepository.findAllByOrderByCreatedAtDesc().stream().map(AnalysisDto::from).toList();
    }

    private static String injectionNote(AnalysisResult r) {
        return r.injectionWarnings() > 0
                ? " | WARNING: " + r.injectionWarnings() + " prompt-injection pattern(s) neutralised " + r.injectionRules()
                : "";
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) if (v != null && !v.isBlank()) return v.trim();
        return "Untitled document";
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
