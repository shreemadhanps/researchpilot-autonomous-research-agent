package com.shreemadhan.researchassistant.agent.tools;

import com.shreemadhan.researchassistant.integration.ArxivClient;
import com.shreemadhan.researchassistant.integration.ArxivPaper;
import org.springframework.stereotype.Component;

import java.util.List;

/** Tool: search arXiv for the newest papers on a topic. */
@Component
public class ArxivSearchTool implements AgentTool {

    public static final String NAME = "arxiv_search";

    private final ArxivClient client;

    public ArxivSearchTool(ArxivClient client) {
        this.client = client;
    }

    @Override public String name() { return NAME; }
    @Override public String description() { return "Searches the arXiv API for the newest papers on a topic"; }

    public List<ArxivPaper> search(String topic, int maxPapers) {
        return client.search(topic, maxPapers, "submittedDate");
    }
}
