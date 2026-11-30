package com.shreemadhan.researchassistant.scheduler;

import com.shreemadhan.researchassistant.agent.AgentOrchestrator;
import com.shreemadhan.researchassistant.agent.KillSwitch;
import com.shreemadhan.researchassistant.entity.LogStatus;
import com.shreemadhan.researchassistant.entity.ResearchTopic;
import com.shreemadhan.researchassistant.entity.TriggerType;
import com.shreemadhan.researchassistant.repository.ResearchTopicRepository;
import com.shreemadhan.researchassistant.service.AgentLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * AUTONOMOUS TRIGGER.
 * Every minute (app.scheduler.poll-ms) it looks for topics whose schedule is due and starts the
 * agent for the first one - no human action needed. Respects the kill switch.
 */
@Component
public class ResearchWorkflowScheduler {

    private static final Logger log = LoggerFactory.getLogger(ResearchWorkflowScheduler.class);

    private final ResearchTopicRepository topicRepository;
    private final AgentOrchestrator orchestrator;
    private final KillSwitch killSwitch;
    private final AgentLogService logService;
    private boolean killSwitchLogged = false;

    public ResearchWorkflowScheduler(ResearchTopicRepository topicRepository, AgentOrchestrator orchestrator,
                                     KillSwitch killSwitch, AgentLogService logService) {
        this.topicRepository = topicRepository;
        this.orchestrator = orchestrator;
        this.killSwitch = killSwitch;
        this.logService = logService;
    }

    @Scheduled(fixedDelayString = "${app.scheduler.poll-ms:60000}", initialDelayString = "${app.scheduler.initial-delay-ms:20000}")
    public void runDueTopics() {
        if (orchestrator.isRunning()) return; // one run at a time

        LocalDateTime now = LocalDateTime.now();
        for (ResearchTopic topic : topicRepository.findByScheduleEnabledTrueAndActiveTrueOrderByNextRunAtAsc()) {
            if (topic.getNextRunAt() != null && topic.getNextRunAt().isAfter(now)) continue;

            if (killSwitch.isEngaged()) {
                if (!killSwitchLogged) {
                    logService.audit("scheduler", "Scheduled run for '" + topic.getName() + "'", LogStatus.BLOCKED,
                            "Skipped because the kill switch is engaged", 0);
                    killSwitchLogged = true;
                }
                return;
            }
            killSwitchLogged = false;
            try {
                log.info("Scheduler starting agent for topic '{}'", topic.getName());
                orchestrator.start(topic.getId(), null, topic.getMaxPapers(), TriggerType.SCHEDULED);
            } catch (Exception e) {
                logService.audit("scheduler", "Scheduled run for '" + topic.getName() + "'", LogStatus.FAILED,
                        "Could not start: " + e.getMessage(), 0);
                // push the topic back so we don't retry every minute
                topic.setNextRunAt(now.plusMinutes(30));
                topicRepository.save(topic);
            }
            return; // start at most one run per poll
        }
    }
}
