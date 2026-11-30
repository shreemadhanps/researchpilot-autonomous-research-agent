package com.shreemadhan.researchassistant.controller;

import com.shreemadhan.researchassistant.dto.Dtos.TopicDto;
import com.shreemadhan.researchassistant.dto.Dtos.TopicRequest;
import com.shreemadhan.researchassistant.security.DestructiveActionGuard;
import com.shreemadhan.researchassistant.service.TopicService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Research topics + their automatic schedules. */
@RestController
@RequestMapping("/api/topics")
public class TopicController {

    private final TopicService topicService;
    private final DestructiveActionGuard guard;

    public TopicController(TopicService topicService, DestructiveActionGuard guard) {
        this.topicService = topicService;
        this.guard = guard;
    }

    @GetMapping
    public List<TopicDto> list() {
        return topicService.list();
    }

    @PostMapping
    public ResponseEntity<TopicDto> create(@Valid @RequestBody TopicRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(topicService.create(req));
    }

    @PutMapping("/{id}")
    public TopicDto update(@PathVariable Long id, @Valid @RequestBody TopicRequest req) {
        return topicService.update(id, req);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @RequestHeader(value = DestructiveActionGuard.HEADER, required = false) String confirm) {
        guard.requireConfirmation(confirm, "a topic");
        topicService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
