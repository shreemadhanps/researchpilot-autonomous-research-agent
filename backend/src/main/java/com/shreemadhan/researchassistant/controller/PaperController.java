package com.shreemadhan.researchassistant.controller;

import com.shreemadhan.researchassistant.dto.Dtos.*;
import com.shreemadhan.researchassistant.entity.PaperSource;
import com.shreemadhan.researchassistant.security.DestructiveActionGuard;
import com.shreemadhan.researchassistant.service.AnalysisService;
import com.shreemadhan.researchassistant.service.PaperService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Research Discovery + Research Library APIs. */
@RestController
@RequestMapping("/api/papers")
public class PaperController {

    private final PaperService paperService;
    private final AnalysisService analysisService;
    private final DestructiveActionGuard guard;

    public PaperController(PaperService paperService, AnalysisService analysisService, DestructiveActionGuard guard) {
        this.paperService = paperService;
        this.analysisService = analysisService;
        this.guard = guard;
    }

    /** GET /api/papers/search?query=transformers&max=10&sortBy=relevance  -> live arXiv search */
    @GetMapping("/search")
    public List<PaperSearchResultDto> search(@RequestParam String query,
                                             @RequestParam(defaultValue = "10") int max,
                                             @RequestParam(defaultValue = "relevance") String sortBy) {
        return paperService.searchArxiv(query, max, sortBy);
    }

    /** GET /api/papers?search=&category=&analysed=&source=  -> saved papers from H2 */
    @GetMapping
    public List<PaperDto> list(@RequestParam(required = false) String search,
                               @RequestParam(required = false) String category,
                               @RequestParam(required = false) Boolean analysed,
                               @RequestParam(required = false) PaperSource source) {
        return paperService.list(search, category, analysed, source);
    }

    @GetMapping("/categories")
    public List<String> categories() {
        return paperService.categories();
    }

    @GetMapping("/{id}")
    public PaperDetailDto get(@PathVariable Long id) {
        return paperService.get(id);
    }

    /** POST /api/papers  -> save a search result (409 if it is a duplicate) */
    @PostMapping
    public ResponseEntity<PaperDto> save(@Valid @RequestBody SavePaperRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paperService.save(req));
    }

    @PutMapping("/{id}/category")
    public PaperDto updateCategory(@PathVariable Long id, @Valid @RequestBody UpdateCategoryRequest req) {
        return paperService.updateCategory(id, req.category());
    }

    /** POST /api/papers/{id}/analyse -> analyse the abstract with Gemini (or local fallback) */
    @PostMapping("/{id}/analyse")
    public AnalysisDto analyse(@PathVariable Long id) {
        return analysisService.analyseSavedPaper(id);
    }

    /** DELETE /api/papers/{id}  (requires header X-Confirm-Action: DELETE) */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @RequestHeader(value = DestructiveActionGuard.HEADER, required = false) String confirm) {
        guard.requireConfirmation(confirm, "a paper");
        paperService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
