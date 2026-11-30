package com.shreemadhan.researchassistant.agent.tools;

import com.shreemadhan.researchassistant.entity.ResearchPaper;
import com.shreemadhan.researchassistant.entity.ResearchTopic;
import com.shreemadhan.researchassistant.integration.ArxivPaper;
import com.shreemadhan.researchassistant.repository.ResearchPaperRepository;
import com.shreemadhan.researchassistant.repository.ResearchTopicRepository;
import com.shreemadhan.researchassistant.service.AnalysisResult;
import com.shreemadhan.researchassistant.service.PaperService;
import org.springframework.stereotype.Component;

/** Tool: stores a paper and its analysis in H2 (insert only - it can never delete or overwrite papers). */
@Component
public class PaperStorageTool implements AgentTool {

    public static final String NAME = "paper_storage";

    private final PaperService paperService;
    private final ResearchTopicRepository topicRepository;
    private final ResearchPaperRepository paperRepository;

    public PaperStorageTool(PaperService paperService, ResearchTopicRepository topicRepository,
                            ResearchPaperRepository paperRepository) {
        this.paperService = paperService;
        this.topicRepository = topicRepository;
        this.paperRepository = paperRepository;
    }

    @Override public String name() { return NAME; }
    @Override public String description() { return "Inserts a new paper and its analysis into the H2 database"; }

    /** Returns the saved paper, or null when it turned out to be a duplicate. */
    public ResearchPaper save(Long topicId, ArxivPaper paper, AnalysisResult analysis) {
        ResearchTopic topic = topicId == null ? null : topicRepository.findById(topicId).orElse(null);
        return paperService.saveFromAgent(topic, paper, analysis);
    }

    /** Result verification: read the row back from the database. */
    public boolean verifyStored(ResearchPaper saved) {
        return saved == null || (saved.getId() != null && paperRepository.existsById(saved.getId()));
    }
}
