package com.shreemadhan.researchassistant.controller;

import com.shreemadhan.researchassistant.dto.Dtos.ReportDto;
import com.shreemadhan.researchassistant.security.DestructiveActionGuard;
import com.shreemadhan.researchassistant.service.ReportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Research report API (generate, list, download as PDF). */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;
    private final DestructiveActionGuard guard;

    public ReportController(ReportService reportService, DestructiveActionGuard guard) {
        this.reportService = reportService;
        this.guard = guard;
    }

    @GetMapping
    public List<ReportDto> list() {
        return reportService.list();
    }

    @GetMapping("/{id}")
    public ReportDto get(@PathVariable Long id) {
        return reportService.get(id);
    }

    /** POST /api/reports/generate?days=7 -> weekly report now */
    @PostMapping("/generate")
    public ResponseEntity<ReportDto> generate(@RequestParam(defaultValue = "7") int days) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reportService.generateWeekly(days));
    }

    /** GET /api/reports/{id}/pdf -> PDF file */
    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        byte[] pdf = reportService.toPdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"research-report-" + id + ".pdf\"")
                .body(pdf);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @RequestHeader(value = DestructiveActionGuard.HEADER, required = false) String confirm) {
        guard.requireConfirmation(confirm, "a report");
        reportService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
