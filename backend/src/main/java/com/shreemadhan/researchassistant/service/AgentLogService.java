package com.shreemadhan.researchassistant.service;

import com.shreemadhan.researchassistant.dto.Dtos.AgentLogDto;
import com.shreemadhan.researchassistant.entity.AgentActionLog;
import com.shreemadhan.researchassistant.entity.LogStatus;
import com.shreemadhan.researchassistant.repository.AgentActionLogRepository;
import com.shreemadhan.researchassistant.repository.AgentExecutionRepository;
import com.shreemadhan.researchassistant.security.SecretMasker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Writes the audit trail. Every tool call (by the agent or by a manual API request)
 * goes through here. Messages are masked so API keys never reach the database.
 */
@Service
public class AgentLogService {

    private static final Logger log = LoggerFactory.getLogger(AgentLogService.class);

    private final AgentActionLogRepository logRepository;
    private final AgentExecutionRepository executionRepository;
    private final SecretMasker masker;

    public AgentLogService(AgentActionLogRepository logRepository, AgentExecutionRepository executionRepository,
                           SecretMasker masker) {
        this.logRepository = logRepository;
        this.executionRepository = executionRepository;
        this.masker = masker;
    }

    /**
     * REQUIRES_NEW = the log row is committed in its own transaction, so it survives even
     * when the surrounding operation fails and is rolled back. That is what an audit trail needs.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AgentActionLog log(Long executionId, Integer stepNumber, String stepName, String toolName,
                              String action, LogStatus status, String message, int attempt, long durationMs) {
        AgentActionLog entry = new AgentActionLog();
        if (executionId != null) entry.setExecution(executionRepository.getReferenceById(executionId));
        entry.setStepNumber(stepNumber);
        entry.setStepName(cut(stepName, 100));
        entry.setToolName(cut(toolName, 100));
        entry.setAction(cut(masker.mask(action), 1000));
        entry.setStatus(status);
        entry.setMessage(cut(masker.mask(message), 4000));
        entry.setAttempt(attempt);
        entry.setDurationMs(durationMs);
        log.info("[agent-log] exec={} step={} tool={} status={} {}", executionId, stepName, toolName, status,
                entry.getMessage());
        return logRepository.save(entry);
    }

    /** Short form for actions outside of an agent run (manual API usage, schedulers). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void audit(String toolName, String action, LogStatus status, String message, long durationMs) {
        log(null, null, null, toolName, action, status, message, 1, durationMs);
    }

    public List<AgentLogDto> forExecution(Long executionId) {
        return logRepository.findByExecutionIdOrderByIdAsc(executionId).stream().map(AgentLogDto::from).toList();
    }

    public List<AgentLogDto> recent(int limit) {
        return logRepository.findAllByOrderByIdDesc(PageRequest.of(0, limit)).stream().map(AgentLogDto::from).toList();
    }

    public List<AgentLogDto> recentProblems(int limit) {
        return logRepository.findByStatusInOrderByIdDesc(
                        List.of(LogStatus.FAILED, LogStatus.WARNING, LogStatus.BLOCKED, LogStatus.RETRY),
                        PageRequest.of(0, limit))
                .stream().map(AgentLogDto::from).toList();
    }

    public List<AgentLogDto> recentToolCalls(int limit) {
        return logRepository.findByToolNameNotNullOrderByIdDesc(PageRequest.of(0, limit))
                .stream().map(AgentLogDto::from).toList();
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max - 3) + "..." : s;
    }
}
