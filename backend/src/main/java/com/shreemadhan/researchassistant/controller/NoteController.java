package com.shreemadhan.researchassistant.controller;

import com.shreemadhan.researchassistant.dto.Dtos.NoteDto;
import com.shreemadhan.researchassistant.dto.Dtos.NoteRequest;
import com.shreemadhan.researchassistant.security.DestructiveActionGuard;
import com.shreemadhan.researchassistant.service.NoteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Smart Notes CRUD API. */
@RestController
@RequestMapping("/api/notes")
public class NoteController {

    private final NoteService noteService;
    private final DestructiveActionGuard guard;

    public NoteController(NoteService noteService, DestructiveActionGuard guard) {
        this.noteService = noteService;
        this.guard = guard;
    }

    @GetMapping
    public List<NoteDto> list(@RequestParam(required = false) String search,
                              @RequestParam(required = false) String category) {
        return noteService.list(search, category);
    }

    @GetMapping("/categories")
    public List<String> categories() {
        return noteService.categories();
    }

    @GetMapping("/{id}")
    public NoteDto get(@PathVariable Long id) {
        return noteService.get(id);
    }

    @PostMapping
    public ResponseEntity<NoteDto> create(@Valid @RequestBody NoteRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(noteService.create(req));
    }

    @PutMapping("/{id}")
    public NoteDto update(@PathVariable Long id, @Valid @RequestBody NoteRequest req) {
        return noteService.update(id, req);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @RequestHeader(value = DestructiveActionGuard.HEADER, required = false) String confirm) {
        guard.requireConfirmation(confirm, "a note");
        noteService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
