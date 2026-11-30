package com.shreemadhan.researchassistant.agent.tools;

import com.shreemadhan.researchassistant.entity.PaperAnalysis;
import com.shreemadhan.researchassistant.entity.ResearchNote;
import com.shreemadhan.researchassistant.entity.ResearchPaper;
import com.shreemadhan.researchassistant.repository.PaperAnalysisRepository;
import com.shreemadhan.researchassistant.repository.ResearchPaperRepository;
import com.shreemadhan.researchassistant.service.NoteService;
import org.springframework.stereotype.Component;

/** Tool: turns a stored analysis into a structured research note. */
@Component
public class NoteGenerationTool implements AgentTool {

    public static final String NAME = "note_generator";

    private final NoteService noteService;
    private final ResearchPaperRepository paperRepository;
    private final PaperAnalysisRepository analysisRepository;

    public NoteGenerationTool(NoteService noteService, ResearchPaperRepository paperRepository,
                              PaperAnalysisRepository analysisRepository) {
        this.noteService = noteService;
        this.paperRepository = paperRepository;
        this.analysisRepository = analysisRepository;
    }

    @Override public String name() { return NAME; }
    @Override public String description() { return "Creates a research note from a paper's analysis"; }

    public ResearchNote createFor(Long paperId, String topicName) {
        ResearchPaper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new IllegalStateException("Paper " + paperId + " not found"));
        PaperAnalysis analysis = analysisRepository.findByPaperId(paperId)
                .orElseThrow(() -> new IllegalStateException("No analysis for paper " + paperId));
        return noteService.createAutoNote(paper, analysis, topicName);
    }
}
