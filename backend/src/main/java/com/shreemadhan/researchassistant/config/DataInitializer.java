package com.shreemadhan.researchassistant.config;

import com.shreemadhan.researchassistant.entity.ResearchTopic;
import com.shreemadhan.researchassistant.entity.User;
import com.shreemadhan.researchassistant.integration.GeminiClient;
import com.shreemadhan.researchassistant.repository.ResearchTopicRepository;
import com.shreemadhan.researchassistant.service.SettingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Runs once at start-up: makes sure a user, settings and one example topic exist.
 * It does NOT create fake papers - every paper in the app comes from arXiv or an upload.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final SettingsService settingsService;
    private final ResearchTopicRepository topicRepository;
    private final GeminiClient geminiClient;

    public DataInitializer(SettingsService settingsService, ResearchTopicRepository topicRepository,
                           GeminiClient geminiClient) {
        this.settingsService = settingsService;
        this.topicRepository = topicRepository;
        this.geminiClient = geminiClient;
    }

    @Override
    public void run(String... args) {
        User user = settingsService.currentUser();
        settingsService.currentSettings();
        if (topicRepository.count() == 0) {
            ResearchTopic t = new ResearchTopic();
            t.setName("retrieval augmented generation");
            t.setDescription("Example topic - edit it or add your own on the Agent Monitoring page");
            t.setOwner(user);
            t.setMaxPapers(3);
            t.setScheduleEnabled(false);
            topicRepository.save(t);
        }
        log.info("==============================================================");
        log.info(" Research Assistant backend is ready on http://localhost:8080");
        log.info(" H2 console: http://localhost:8080/h2-console  (JDBC URL jdbc:h2:file:./data/researchdb, user sa)");
        log.info(" Gemini configured: {}", geminiClient.isConfigured()
                ? "YES (key " + geminiClient.maskedKey() + ", model " + geminiClient.getDefaultModel() + ")"
                : "NO - the agent will use the offline local_analysis tool");
        log.info("==============================================================");
    }
}
