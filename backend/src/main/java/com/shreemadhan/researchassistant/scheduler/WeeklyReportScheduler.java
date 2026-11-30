package com.shreemadhan.researchassistant.scheduler;

import com.shreemadhan.researchassistant.entity.LogStatus;
import com.shreemadhan.researchassistant.service.AgentLogService;
import com.shreemadhan.researchassistant.service.ReportService;
import com.shreemadhan.researchassistant.service.SettingsService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Generates the weekly research report automatically (default: Monday 08:00). */
@Component
public class WeeklyReportScheduler {

    private final ReportService reportService;
    private final SettingsService settingsService;
    private final AgentLogService logService;

    public WeeklyReportScheduler(ReportService reportService, SettingsService settingsService,
                                 AgentLogService logService) {
        this.reportService = reportService;
        this.settingsService = settingsService;
        this.logService = logService;
    }

    @Scheduled(cron = "${app.scheduler.weekly-report-cron:0 0 8 * * MON}")
    public void generateWeeklyReport() {
        if (!settingsService.currentSettings().isWeeklyReportEnabled()) return;
        try {
            var report = reportService.generateWeekly(7);
            logService.audit("report_generator", "Scheduled weekly report", LogStatus.SUCCESS,
                    "Created report #" + report.id(), 0);
        } catch (Exception e) {
            logService.audit("report_generator", "Scheduled weekly report", LogStatus.FAILED, e.getMessage(), 0);
        }
    }
}
