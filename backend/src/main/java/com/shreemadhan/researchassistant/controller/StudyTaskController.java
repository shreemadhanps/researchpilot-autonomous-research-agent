package com.shreemadhan.researchassistant.controller;

import com.shreemadhan.researchassistant.dto.Dtos.TaskDto;
import com.shreemadhan.researchassistant.dto.Dtos.TaskRequest;
import com.shreemadhan.researchassistant.entity.TaskType;
import com.shreemadhan.researchassistant.security.DestructiveActionGuard;
import com.shreemadhan.researchassistant.service.StudyTaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Study Planner + deadline management API. */
@RestController
@RequestMapping("/api/tasks")
public class StudyTaskController {

    private final StudyTaskService taskService;
    private final DestructiveActionGuard guard;

    public StudyTaskController(StudyTaskService taskService, DestructiveActionGuard guard) {
        this.taskService = taskService;
        this.guard = guard;
    }

    /** GET /api/tasks?status=all|pending|completed|overdue&type=EXAM */
    @GetMapping
    public List<TaskDto> list(@RequestParam(defaultValue = "all") String status,
                              @RequestParam(required = false) TaskType type) {
        return taskService.list(status, type);
    }

    /** GET /api/tasks/upcoming?days=7 */
    @GetMapping("/upcoming")
    public List<TaskDto> upcoming(@RequestParam(defaultValue = "7") int days) {
        return taskService.upcoming(Math.max(1, Math.min(days, 365)));
    }

    /** GET /api/tasks/reminders -> overdue tasks + tasks inside the reminder window */
    @GetMapping("/reminders")
    public List<TaskDto> reminders() {
        return taskService.reminders();
    }

    @GetMapping("/{id}")
    public TaskDto get(@PathVariable Long id) {
        return taskService.get(id);
    }

    @PostMapping
    public ResponseEntity<TaskDto> create(@Valid @RequestBody TaskRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.create(req));
    }

    @PutMapping("/{id}")
    public TaskDto update(@PathVariable Long id, @Valid @RequestBody TaskRequest req) {
        return taskService.update(id, req);
    }

    @PatchMapping("/{id}/toggle")
    public TaskDto toggle(@PathVariable Long id) {
        return taskService.toggleComplete(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @RequestHeader(value = DestructiveActionGuard.HEADER, required = false) String confirm) {
        guard.requireConfirmation(confirm, "a task");
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
