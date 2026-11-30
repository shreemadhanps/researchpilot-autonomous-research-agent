package com.shreemadhan.researchassistant.service;

import com.shreemadhan.researchassistant.dto.Dtos.*;
import com.shreemadhan.researchassistant.entity.LogStatus;
import com.shreemadhan.researchassistant.entity.PaperSource;
import com.shreemadhan.researchassistant.entity.ResearchPaper;
import com.shreemadhan.researchassistant.entity.ResearchTopic;
import com.shreemadhan.researchassistant.exception.ApiException;
import com.shreemadhan.researchassistant.integration.ArxivClient;
import com.shreemadhan.researchassistant.integration.ArxivPaper;
import com.shreemadhan.researchassistant.repository.PaperAnalysisRepository;
import com.shreemadhan.researchassistant.repository.ResearchNoteRepository;
import com.shreemadhan.researchassistant.repository.ResearchPaperRepository;
import com.shreemadhan.researchassistant.repository.ResearchTopicRepository;
import com.shreemadhan.researchassistant.security.PromptInjectionGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/** Research Discovery (arXiv search) + Research Library (saved papers). */
@Service
public class PaperService {

    private final ArxivClient arxivClient;
    private final ResearchPaperRepository paperRepository;
    private final PaperAnalysisRepository analysisRepository;
    private final ResearchNoteRepository noteRepository;
    private final ResearchTopicRepository topicRepository;
    private final AnalysisService analysisService;
    private final AgentLogService logService;
    private final PromptInjectionGuard guard;

    public PaperService(ArxivClient arxivClient, ResearchPaperRepository paperRepository,
                        PaperAnalysisRepository analysisRepository, ResearchNoteRepository noteRepository,
                        ResearchTopicRepository topicRepository, AnalysisService analysisService,
                        AgentLogService logService, PromptInjectionGuard guard) {
        this.arxivClient = arxivClient;
        this.paperRepository = paperRepository;
        this.analysisRepository = analysisRepository;
        this.noteRepository = noteRepository;
        this.topicRepository = topicRepository;
        this.analysisService = analysisService;
        this.logService = logService;
        this.guard = guard;
    }

    // ------------------------------------------------------------- discovery

    public List<PaperSearchResultDto> searchArxiv(String query, int max, String sortBy) {
        String topic = guard.sanitizeTopic(query);
        if (topic.length() < 2) throw ApiException.badRequest("Please enter a research topic (min. 2 characters)");
        long start = System.currentTimeMillis();
        try {
            List<ArxivPaper> found = arxivClient.search(topic, max, sortBy);
            logService.audit("arxiv_search", "Manual search '" + topic + "'", LogStatus.SUCCESS,
                    found.size() + " papers returned", System.currentTimeMillis() - start);
            return found.stream().filter(ArxivPaper::isValid).map(p -> new PaperSearchResultDto(
                    p.externalId(), p.title(), p.authorsAsText(), p.summary(), p.publishedDate(), p.pdfUrl(),
                    p.absUrl(), p.primaryCategory(),
                    paperRepository.existsByExternalId(p.externalId())
                            || paperRepository.existsByTitleKey(titleKey(p.title())))).toList();
        } catch (RuntimeException e) {
            logService.audit("arxiv_search", "Manual search '" + topic + "'", LogStatus.FAILED,
                    e.getMessage(), System.currentTimeMillis() - start);
            throw e;
        }
    }

    // --------------------------------------------------------------- library

    @Transactional
    public PaperDto save(SavePaperRequest req) {
        if (isDuplicate(req.externalId(), req.title())) {
            throw ApiException.conflict("This paper is already in your library");
        }
        ResearchPaper p = new ResearchPaper();
        p.setExternalId(req.externalId().trim());
        p.setTitle(req.title().trim());
        p.setTitleKey(titleKey(req.title()));
        p.setAuthors(req.authors());
        p.setAbstractText(req.abstractText());
        p.setPublishedDate(req.publishedDate());
        p.setPdfUrl(safeUrl(req.pdfUrl()));
        p.setAbsUrl(safeUrl(req.absUrl()));
        p.setPrimaryCategory(req.primaryCategory());
        p.setUserCategory(req.userCategory() == null || req.userCategory().isBlank()
                ? req.primaryCategory() : req.userCategory().trim());
        p.setSource(PaperSource.ARXIV);
        if (req.topicId() != null) {
            p.setTopic(topicRepository.findById(req.topicId()).orElse(null));
        }
        PaperDto dto = PaperDto.from(paperRepository.save(p));
        logService.audit("library", "Save paper " + p.getExternalId(), LogStatus.SUCCESS, p.getTitle(), 0);
        return dto;
    }

    /** Used by the agent: stores a paper + its analysis in ONE transaction. Returns null if duplicate. */
    @Transactional
    public ResearchPaper saveFromAgent(ResearchTopic topic, ArxivPaper ap, AnalysisResult analysis) {
        if (isDuplicate(ap.externalId(), ap.title())) return null;
        ResearchPaper p = new ResearchPaper();
        p.setExternalId(ap.externalId());
        p.setTitle(ap.title());
        p.setTitleKey(titleKey(ap.title()));
        String authors = ap.authorsAsText();
        p.setAuthors(authors.length() > 4000 ? authors.substring(0, 4000) : authors);
        p.setAbstractText(ap.summary());
        p.setPublishedDate(ap.publishedDate());
        p.setPdfUrl(safeUrl(ap.pdfUrl()));
        p.setAbsUrl(safeUrl(ap.absUrl()));
        p.setPrimaryCategory(ap.primaryCategory());
        p.setUserCategory(ap.primaryCategory());
        p.setSource(PaperSource.ARXIV);
        p.setTopic(topic);
        p = paperRepository.save(p);
        if (analysis != null) analysisService.saveAnalysis(p, analysis);
        return p;
    }

    public boolean isDuplicate(String externalId, String title) {
        return (externalId != null && paperRepository.existsByExternalId(externalId.trim()))
                || (title != null && paperRepository.existsByTitleKey(titleKey(title)));
    }

    public List<PaperDto> list(String search, String category, Boolean analysed, PaperSource source) {
        String q = search == null ? "" : search.toLowerCase(Locale.ROOT).trim();
        return paperRepository.findAllByOrderBySavedAtDesc().stream()
                .filter(p -> q.isEmpty() || contains(p.getTitle(), q) || contains(p.getAuthors(), q)
                        || contains(p.getAbstractText(), q) || contains(p.getExternalId(), q))
                .filter(p -> category == null || category.isBlank()
                        || category.equalsIgnoreCase(p.getUserCategory())
                        || category.equalsIgnoreCase(p.getPrimaryCategory()))
                .filter(p -> analysed == null || p.isAnalysed() == analysed)
                .filter(p -> source == null || p.getSource() == source)
                .map(PaperDto::from)
                .toList();
    }

    public List<String> categories() {
        TreeSet<String> set = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (ResearchPaper p : paperRepository.findAll()) {
            if (p.getUserCategory() != null && !p.getUserCategory().isBlank()) set.add(p.getUserCategory());
        }
        return List.copyOf(set);
    }

    public PaperDetailDto get(Long id) {
        ResearchPaper p = paperRepository.findById(id).orElseThrow(() -> ApiException.notFound("Paper", id));
        AnalysisDto analysis = analysisRepository.findByPaperId(id).map(AnalysisDto::from).orElse(null);
        List<NoteDto> notes = noteRepository.findByPaperId(id).stream().map(NoteDto::from).toList();
        return new PaperDetailDto(PaperDto.from(p), analysis, notes);
    }

    @Transactional
    public PaperDto updateCategory(Long id, String category) {
        ResearchPaper p = paperRepository.findById(id).orElseThrow(() -> ApiException.notFound("Paper", id));
        p.setUserCategory(category == null || category.isBlank() ? null : category.trim());
        return PaperDto.from(paperRepository.save(p));
    }

    /** Deletes the paper and its analysis. Notes are kept but unlinked. */
    @Transactional
    public void delete(Long id) {
        ResearchPaper p = paperRepository.findById(id).orElseThrow(() -> ApiException.notFound("Paper", id));
        noteRepository.unlinkPaper(id);
        analysisRepository.findByPaperId(id).ifPresent(analysisRepository::delete);
        paperRepository.delete(p);
        logService.audit("library", "Delete paper " + p.getExternalId(), LogStatus.INFO,
                "Deleted by user with confirmation: " + p.getTitle(), 0);
    }

    // --------------------------------------------------------------- helpers

    /** Lower-case letters and digits only - "Deep  Learning!" and "deep learning" give the same key. */
    public static String titleKey(String title) {
        if (title == null) return "";
        String k = title.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
        return k.length() > 1000 ? k.substring(0, 1000) : k;
    }

    private static boolean contains(String field, String q) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(q);
    }

    private static String safeUrl(String url) {
        if (url == null) return null;
        String u = url.trim();
        return (u.startsWith("https://") || u.startsWith("http://")) && u.length() <= 500 ? u : null;
    }
}
