package com.shreemadhan.researchassistant.service;

import com.shreemadhan.researchassistant.agent.KillSwitch;
import com.shreemadhan.researchassistant.dto.Dtos.*;
import com.shreemadhan.researchassistant.entity.AgentExecution;
import com.shreemadhan.researchassistant.entity.ExecutionStatus;
import com.shreemadhan.researchassistant.entity.ResearchPaper;
import com.shreemadhan.researchassistant.repository.*;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/** Numbers and chart data for the Dashboard page - all computed from H2. */
@Service
public class DashboardService {

    private final ResearchPaperRepository paperRepository;
    private final ResearchNoteRepository noteRepository;
    private final StudyTaskRepository taskRepository;
    private final AgentExecutionRepository executionRepository;
    private final AgentLogService logService;
    private final StudyTaskService taskService;
    private final KillSwitch killSwitch;

    public DashboardService(ResearchPaperRepository paperRepository, ResearchNoteRepository noteRepository,
                            StudyTaskRepository taskRepository, AgentExecutionRepository executionRepository,
                            AgentLogService logService, StudyTaskService taskService, KillSwitch killSwitch) {
        this.paperRepository = paperRepository;
        this.noteRepository = noteRepository;
        this.taskRepository = taskRepository;
        this.executionRepository = executionRepository;
        this.logService = logService;
        this.taskService = taskService;
        this.killSwitch = killSwitch;
    }

    public DashboardDto build() {
        List<ResearchPaper> papers = paperRepository.findAll();
        Optional<AgentExecution> last = executionRepository.findFirstByOrderByIdDesc();

        // papers per day for the last 14 days
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd MMM");
        Map<LocalDate, Long> perDay = papers.stream().filter(p -> p.getSavedAt() != null)
                .collect(Collectors.groupingBy(p -> p.getSavedAt().toLocalDate(), Collectors.counting()));
        List<ChartPoint> papersPerDay = new ArrayList<>();
        for (int i = 13; i >= 0; i--) {
            LocalDate d = LocalDate.now().minusDays(i);
            papersPerDay.add(new ChartPoint(d.format(f), perDay.getOrDefault(d, 0L)));
        }

        List<ChartPoint> byCategory = papers.stream()
                .collect(Collectors.groupingBy(p -> p.getUserCategory() == null ? "Uncategorised" : p.getUserCategory(),
                        Collectors.counting()))
                .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(8)
                .map(e -> new ChartPoint(e.getKey(), e.getValue())).toList();

        List<ChartPoint> byStatus = new ArrayList<>();
        for (ExecutionStatus s : ExecutionStatus.values()) {
            long c = executionRepository.countByStatus(s);
            if (c > 0) byStatus.add(new ChartPoint(s.name(), c));
        }

        boolean running = last.map(e -> e.getStatus() == ExecutionStatus.RUNNING).orElse(false);
        return new DashboardDto(
                papers.size(),
                paperRepository.countByAnalysedTrue(),
                noteRepository.count(),
                taskRepository.countByCompletedFalseAndDueDateAfter(LocalDateTime.now()),
                taskRepository.countByCompletedTrue(),
                executionRepository.count(),
                running,
                killSwitch.isEngaged(),
                last.map(e -> e.getStatus().name()).orElse("NEVER_RUN"),
                paperRepository.findTop5ByOrderBySavedAtDesc().stream().map(PaperDto::from).toList(),
                taskService.upcoming(14).stream().limit(5).toList(),
                logService.recent(10),
                papersPerDay,
                byCategory,
                byStatus);
    }
}
