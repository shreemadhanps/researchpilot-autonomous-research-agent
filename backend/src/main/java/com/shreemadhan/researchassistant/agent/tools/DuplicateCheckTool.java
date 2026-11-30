package com.shreemadhan.researchassistant.agent.tools;

import com.shreemadhan.researchassistant.integration.ArxivPaper;
import com.shreemadhan.researchassistant.service.PaperService;
import org.springframework.stereotype.Component;

/** Tool: checks H2 for an existing paper with the same arXiv id or the same title. */
@Component
public class DuplicateCheckTool implements AgentTool {

    public static final String NAME = "duplicate_check";

    private final PaperService paperService;

    public DuplicateCheckTool(PaperService paperService) {
        this.paperService = paperService;
    }

    @Override public String name() { return NAME; }
    @Override public String description() { return "Checks the library for the same arXiv id or title"; }

    public Boolean isDuplicate(ArxivPaper paper) {
        return paperService.isDuplicate(paper.externalId(), paper.title());
    }
}
