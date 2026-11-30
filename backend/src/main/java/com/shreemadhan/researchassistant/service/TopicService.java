package com.shreemadhan.researchassistant.service;

import com.shreemadhan.researchassistant.dto.Dtos.TopicDto;
import com.shreemadhan.researchassistant.dto.Dtos.TopicRequest;
import com.shreemadhan.researchassistant.entity.ResearchTopic;
import com.shreemadhan.researchassistant.exception.ApiException;
import com.shreemadhan.researchassistant.repository.AgentExecutionRepository;
import com.shreemadhan.researchassistant.repository.ResearchPaperRepository;
import com.shreemadhan.researchassistant.repository.ResearchReportRepository;
import com.shreemadhan.researchassistant.repository.ResearchTopicRepository;
import com.shreemadhan.researchassistant.security.PromptInjectionGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Research topics that the agent investigates (and their schedules). */
@Service
public class TopicService {

    private final ResearchTopicRepository topicRepository;
    private final ResearchPaperRepository paperRepository;
    private final AgentExecutionRepository executionRepository;
    private final ResearchReportRepository reportRepository;
    private final SettingsService settingsService;
    private final PromptInjectionGuard guard;

    public TopicService(ResearchTopicRepository topicRepository, ResearchPaperRepository paperRepository,
                        AgentExecutionRepository executionRepository, ResearchReportRepository reportRepository,
                        SettingsService settingsService, PromptInjectionGuard guard) {
        this.topicRepository = topicRepository;
        this.paperRepository = paperRepository;
        this.executionRepository = executionRepository;
        this.reportRepository = reportRepository;
        this.settingsService = settingsService;
        this.guard = guard;
    }

    public List<TopicDto> list() {
        return topicRepository.findAllByOrderByNameAsc().stream().map(TopicDto::from).toList();
    }

    public List<TopicDto> scheduled() {
        return topicRepository.findByScheduleEnabledTrueAndActiveTrueOrderByNextRunAtAsc().stream()
                .map(TopicDto::from).toList();
    }

    public ResearchTopic find(Long id) {
        return topicRepository.findById(id).orElseThrow(() -> ApiException.notFound("Topic", id));
    }

    @Transactional
    public TopicDto create(TopicRequest req) {
        String name = cleanName(req.name());
        if (topicRepository.findByNameIgnoreCase(name).isPresent()) {
            throw ApiException.conflict("A topic named '" + name + "' already exists");
        }
        ResearchTopic t = new ResearchTopic();
        t.setOwner(settingsService.currentUser());
        t.setName(name);
        apply(t, req);
        if (t.isScheduleEnabled()) t.setNextRunAt(LocalDateTime.now().plusMinutes(1));
        return TopicDto.from(topicRepository.save(t));
    }

    @Transactional
    public TopicDto update(Long id, TopicRequest req) {
        ResearchTopic t = find(id);
        String name = cleanName(req.name());
        topicRepository.findByNameIgnoreCase(name).ifPresent(other -> {
            if (!other.getId().equals(id)) throw ApiException.conflict("A topic named '" + name + "' already exists");
        });
        boolean wasScheduled = t.isScheduleEnabled();
        t.setName(name);
        apply(t, req);
        if (t.isScheduleEnabled() && (!wasScheduled || t.getNextRunAt() == null)) {
            t.setNextRunAt(LocalDateTime.now().plusMinutes(1));
        }
        if (!t.isScheduleEnabled()) t.setNextRunAt(null);
        return TopicDto.from(topicRepository.save(t));
    }

    @Transactional
    public void delete(Long id) {
        ResearchTopic t = find(id);
        paperRepository.clearTopic(id);
        executionRepository.clearTopic(id);
        reportRepository.clearTopic(id);
        topicRepository.delete(t);
    }

    /** Used by the agent when the user typed a free-text topic. */
    @Transactional
    public ResearchTopic getOrCreate(String rawName) {
        String name = cleanName(rawName);
        return topicRepository.findByNameIgnoreCase(name).orElseGet(() -> {
            ResearchTopic t = new ResearchTopic();
            t.setName(name);
            t.setOwner(settingsService.currentUser());
            t.setMaxPapers(settingsService.currentSettings().getMaxPapersPerRun());
            return topicRepository.save(t);
        });
    }

    @Transactional
    public void markRun(Long topicId) {
        topicRepository.findById(topicId).ifPresent(t -> {
            t.setLastRunAt(LocalDateTime.now());
            if (t.isScheduleEnabled()) t.setNextRunAt(LocalDateTime.now().plusHours(t.getIntervalHours()));
            topicRepository.save(t);
        });
    }

    private void apply(ResearchTopic t, TopicRequest req) {
        t.setDescription(req.description());
        if (req.active() != null) t.setActive(req.active());
        if (req.scheduleEnabled() != null) t.setScheduleEnabled(req.scheduleEnabled());
        if (req.intervalHours() != null) t.setIntervalHours(req.intervalHours());
        if (req.maxPapers() != null) t.setMaxPapers(req.maxPapers());
    }

    private String cleanName(String raw) {
        String name = guard.sanitizeTopic(raw);
        if (name.length() < 2) throw ApiException.badRequest("Topic name must contain at least 2 letters or digits");
        return name;
    }
}
