package com.shreemadhan.researchassistant.service;

import com.shreemadhan.researchassistant.dto.Dtos.TaskDto;
import com.shreemadhan.researchassistant.dto.Dtos.TaskRequest;
import com.shreemadhan.researchassistant.entity.LogStatus;
import com.shreemadhan.researchassistant.entity.StudyTask;
import com.shreemadhan.researchassistant.entity.TaskPriority;
import com.shreemadhan.researchassistant.entity.TaskType;
import com.shreemadhan.researchassistant.entity.UserSettings;
import com.shreemadhan.researchassistant.exception.ApiException;
import com.shreemadhan.researchassistant.repository.StudyTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/** Study Planner: assignments, exams, research deadlines + reminders. */
@Service
public class StudyTaskService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    private final StudyTaskRepository taskRepository;
    private final SettingsService settingsService;
    private final AgentLogService logService;

    public StudyTaskService(StudyTaskRepository taskRepository, SettingsService settingsService,
                            AgentLogService logService) {
        this.taskRepository = taskRepository;
        this.settingsService = settingsService;
        this.logService = logService;
    }

    /** status: all | pending | completed | overdue */
    public List<TaskDto> list(String status, TaskType type) {
        LocalDateTime now = LocalDateTime.now();
        return taskRepository.findAllByOrderByDueDateAsc().stream()
                .filter(t -> type == null || t.getTaskType() == type)
                .filter(t -> switch (status == null ? "all" : status.toLowerCase()) {
                    case "pending" -> !t.isCompleted();
                    case "completed" -> t.isCompleted();
                    case "overdue" -> !t.isCompleted() && t.getDueDate().isBefore(now);
                    default -> true;
                })
                .map(TaskDto::from)
                .toList();
    }

    public List<TaskDto> upcoming(int days) {
        LocalDateTime now = LocalDateTime.now();
        return taskRepository.findByCompletedFalseAndDueDateBetweenOrderByDueDateAsc(now, now.plusDays(days))
                .stream().map(TaskDto::from).toList();
    }

    /** Reminders = unfinished tasks that are overdue or due within the reminder window from Settings. */
    public List<TaskDto> reminders() {
        UserSettings s = settingsService.currentSettings();
        if (!s.isNotificationsEnabled()) return List.of();
        LocalDateTime limit = LocalDateTime.now().plusHours(s.getReminderHoursBefore());
        return taskRepository.findAllByOrderByDueDateAsc().stream()
                .filter(t -> !t.isCompleted() && t.getDueDate().isBefore(limit))
                .map(TaskDto::from)
                .toList();
    }

    public TaskDto get(Long id) {
        return TaskDto.from(find(id));
    }

    @Transactional
    public TaskDto create(TaskRequest req) {
        StudyTask t = new StudyTask();
        apply(t, req);
        return TaskDto.from(taskRepository.save(t));
    }

    @Transactional
    public TaskDto update(Long id, TaskRequest req) {
        StudyTask t = find(id);
        LocalDateTime oldDue = t.getDueDate();
        apply(t, req);
        if (!Objects.equals(oldDue, t.getDueDate())) t.setReminderGenerated(false);
        return TaskDto.from(taskRepository.save(t));
    }

    @Transactional
    public TaskDto toggleComplete(Long id) {
        StudyTask t = find(id);
        t.setCompleted(!t.isCompleted());
        return TaskDto.from(taskRepository.save(t));
    }

    @Transactional
    public void delete(Long id) {
        taskRepository.delete(find(id));
    }

    /**
     * Called by ReminderScheduler. Generates in-app reminders (recorded in the activity log).
     * Safety rule: no e-mails or messages are sent - reminders are shown inside the app only.
     */
    @Transactional
    public int generateReminders() {
        UserSettings s = settingsService.currentSettings();
        if (!s.isNotificationsEnabled()) return 0;
        LocalDateTime now = LocalDateTime.now();
        List<StudyTask> due = taskRepository.findByCompletedFalseAndReminderGeneratedFalseAndDueDateBetween(
                now.minusDays(30), now.plusHours(s.getReminderHoursBefore()));
        for (StudyTask t : due) {
            t.setReminderGenerated(true);
            taskRepository.save(t);
            String when = t.getDueDate().isBefore(now) ? "is OVERDUE (was due " : "is due ";
            logService.audit("reminder_service", "Reminder for task #" + t.getId(), LogStatus.INFO,
                    "Reminder: " + t.getTaskType() + " '" + t.getTitle() + "' " + when + t.getDueDate().format(FMT)
                            + (t.getDueDate().isBefore(now) ? ")" : ""), 0);
        }
        return due.size();
    }

    private void apply(StudyTask t, TaskRequest req) {
        t.setTitle(req.title().trim());
        t.setDescription(req.description());
        t.setTaskType(req.taskType());
        t.setDueDate(req.dueDate());
        t.setPriority(req.priority() == null ? TaskPriority.MEDIUM : req.priority());
        if (req.completed() != null) t.setCompleted(req.completed());
    }

    private StudyTask find(Long id) {
        return taskRepository.findById(id).orElseThrow(() -> ApiException.notFound("Task", id));
    }
}
