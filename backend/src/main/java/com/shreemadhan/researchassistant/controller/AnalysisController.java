package com.shreemadhan.researchassistant.controller;

import com.shreemadhan.researchassistant.dto.Dtos.AnalysisDto;
import com.shreemadhan.researchassistant.dto.Dtos.PaperDetailDto;
import com.shreemadhan.researchassistant.service.AnalysisService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** AI Paper Analysis APIs (PDF upload). */
@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final AnalysisService analysisService;

    public AnalysisController(AnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    /** POST /api/analysis/upload (multipart: file, title?, category?) */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PaperDetailDto> upload(@RequestParam("file") MultipartFile file,
                                                 @RequestParam(value = "title", required = false) String title,
                                                 @RequestParam(value = "category", required = false) String category) {
        return ResponseEntity.status(HttpStatus.CREATED).body(analysisService.uploadAndAnalyse(file, title, category));
    }

    /** GET /api/analysis -> all analyses, newest first */
    @GetMapping
    public List<AnalysisDto> list() {
        return analysisService.listAll();
    }
}
