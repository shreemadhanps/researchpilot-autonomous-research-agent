package com.shreemadhan.researchassistant.agent.tools;

import com.shreemadhan.researchassistant.entity.ResearchReport;
import com.shreemadhan.researchassistant.entity.ResearchTopic;
import com.shreemadhan.researchassistant.repository.ResearchTopicRepository;
import com.shreemadhan.researchassistant.service.ReportService;
import org.springframework.stereotype.Component;

import java.util.List;

/** Tool: writes the research report for an agent run. */
@Component
public class ReportGenerationTool implements AgentTool {

    public static final String NAME = "report_generator";

    private final ReportService reportService;
    private final ResearchTopicRepository topicRepository;

    public ReportGenerationTool(ReportService reportService, ResearchTopicRepository topicRepository) {
        this.reportService = reportService;
        this.topicRepository = topicRepository;
    }

    @Override public String name() { return NAME; }
    @Override public String description() { return "Generates the research report for the run"; }

    public ResearchReport generate(Long executionId, Long topicId, List<Long> savedPaperIds, int found,
                                   int skipped, int notes, List<String> warnings) {
        ResearchTopic topic = topicId == null ? null : topicRepository.findById(topicId).orElse(null);
        return reportService.generateForExecution(executionId, topic, savedPaperIds, found, skipped, notes, warnings);
    }
}
