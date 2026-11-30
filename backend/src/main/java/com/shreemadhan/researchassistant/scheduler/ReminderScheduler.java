package com.shreemadhan.researchassistant.scheduler;

import com.shreemadhan.researchassistant.service.StudyTaskService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Checks deadlines every 15 minutes and generates in-app reminders (never e-mails). */
@Component
public class ReminderScheduler {

    private final StudyTaskService taskService;

    public ReminderScheduler(StudyTaskService taskService) {
        this.taskService = taskService;
    }

    @Scheduled(fixedDelayString = "${app.scheduler.reminder-poll-ms:900000}", initialDelay = 15000)
    public void checkDeadlines() {
        taskService.generateReminders();
    }
}
