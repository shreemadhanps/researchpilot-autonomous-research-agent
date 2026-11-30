package com.shreemadhan.researchassistant.controller;

import com.shreemadhan.researchassistant.agent.AgentOrchestrator;
import com.shreemadhan.researchassistant.agent.AgentTraceWriter;
import com.shreemadhan.researchassistant.agent.ToolRegistry;
import com.shreemadhan.researchassistant.dto.Dtos.*;
import com.shreemadhan.researchassistant.entity.AgentExecution;
import com.shreemadhan.researchassistant.entity.TriggerType;
import com.shreemadhan.researchassistant.exception.ApiException;
import com.shreemadhan.researchassistant.repository.AgentExecutionRepository;
import com.shreemadhan.researchassistant.service.AgentLogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Agent execution + monitoring + kill switch API. */
@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private final AgentOrchestrator orchestrator;
    private final AgentExecutionRepository executionRepository;
    private final AgentLogService logService;
    private final ToolRegistry toolRegistry;
    private final AgentTraceWriter traceWriter;

    public AgentController(AgentOrchestrator orchestrator, AgentExecutionRepository executionRepository,
                           AgentLogService logService, ToolRegistry toolRegistry, AgentTraceWriter traceWriter) {
        this.orchestrator = orchestrator;
        this.executionRepository = executionRepository;
        this.logService = logService;
        this.toolRegistry = toolRegistry;
        this.traceWriter = traceWriter;
    }

    @GetMapping("/status")
    public AgentStatusDto status() {
        return orchestrator.status();
    }

    /** POST /api/agent/start  {"topicId": 1}  or  {"topic": "graph neural networks", "maxPapers": 3} */
    @PostMapping("/start")
    public ResponseEntity<AgentExecutionDto> start(@Valid @RequestBody AgentRunRequest req) {
        AgentExecutionDto dto = orchestrator.start(req.topicId(), req.topic(), req.maxPapers(), TriggerType.MANUAL);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(dto);
    }

    /** Graceful stop (finishes the current tool call). */
    @PostMapping("/stop")
    public AgentStatusDto stop() {
        return orchestrator.requestStop();
    }

    /** KILL SWITCH - blocks every new tool call and cancels in-flight requests. */
    @PostMapping("/kill")
    public AgentStatusDto kill(@Valid @RequestBody(required = false) KillRequest req) {
        return orchestrator.kill(req == null ? null : req.reason());
    }

    @PostMapping("/kill/reset")
    public AgentStatusDto resetKill() {
        return orchestrator.resetKillSwitch();
    }

    @GetMapping("/executions")
    public List<AgentExecutionDto> executions() {
        return executionRepository.findTop20ByOrderByIdDesc().stream().map(AgentExecutionDto::from).toList();
    }

    @GetMapping("/executions/{id}")
    public AgentExecutionDto execution(@PathVariable Long id) {
        return AgentExecutionDto.from(find(id));
    }

    @GetMapping("/executions/{id}/logs")
    public List<AgentLogDto> executionLogs(@PathVariable Long id) {
        find(id);
        return logService.forExecution(id);
    }

    /** Download the JSON trace file of a run. */
    @GetMapping("/executions/{id}/trace")
    public ResponseEntity<byte[]> trace(@PathVariable Long id) throws Exception {
        AgentExecution e = find(id);
        if (e.getTracePath() == null) throw ApiException.notFound("Trace of execution", id);
        Path path = Path.of(e.getTracePath()).toAbsolutePath().normalize();
        if (!path.startsWith(traceWriter.getTracesDir()) || !Files.exists(path)) {
            throw ApiException.notFound("Trace file of execution", id);
        }
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + path.getFileName() + "\"")
                .body(Files.readAllBytes(path));
    }

    /** Tool execution history across all runs and manual calls. */
    @GetMapping("/logs/recent")
    public List<AgentLogDto> recentLogs(@RequestParam(defaultValue = "50") int limit) {
        return logService.recentToolCalls(Math.max(1, Math.min(limit, 500)));
    }

    /** Errors and warnings. */
    @GetMapping("/logs/problems")
    public List<AgentLogDto> problems(@RequestParam(defaultValue = "30") int limit) {
        return logService.recentProblems(Math.max(1, Math.min(limit, 500)));
    }

    @GetMapping("/tools")
    public List<ToolRegistry.ToolInfo> tools() {
        return toolRegistry.describe();
    }

    private AgentExecution find(Long id) {
        return executionRepository.findById(id).orElseThrow(() -> ApiException.notFound("Execution", id));
    }
}
