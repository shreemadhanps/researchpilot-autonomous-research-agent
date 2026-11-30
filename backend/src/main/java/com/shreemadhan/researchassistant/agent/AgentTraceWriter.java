package com.shreemadhan.researchassistant.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shreemadhan.researchassistant.dto.Dtos.AgentExecutionDto;
import com.shreemadhan.researchassistant.dto.Dtos.AgentLogDto;
import com.shreemadhan.researchassistant.entity.AgentExecution;
import com.shreemadhan.researchassistant.security.SecretMasker;
import com.shreemadhan.researchassistant.service.AgentLogService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes a JSON execution trace for every run to the traces/ folder:
 * the execution summary + every logged action/tool call in order.
 */
@Component
public class AgentTraceWriter {

    private final ObjectMapper mapper;
    private final AgentLogService logService;
    private final SecretMasker masker;
    private final Path tracesDir;

    public AgentTraceWriter(ObjectMapper mapper, AgentLogService logService, SecretMasker masker,
                            @Value("${app.agent.traces-dir:../traces}") String tracesDir) {
        this.mapper = mapper;
        this.logService = logService;
        this.masker = masker;
        this.tracesDir = Path.of(tracesDir).toAbsolutePath().normalize();
    }

    public String write(AgentExecution execution) throws Exception {
        Files.createDirectories(tracesDir);
        List<AgentLogDto> logs = logService.forExecution(execution.getId());
        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("traceVersion", 1);
        trace.put("generatedAt", LocalDateTime.now().toString());
        trace.put("execution", AgentExecutionDto.from(execution));
        trace.put("toolCalls", logs.stream().filter(l -> l.toolName() != null
                && !TaskPlanner.INTERNAL.equals(l.toolName()) && !"Step started".equals(l.action())).count());
        trace.put("events", logs);

        String file = "execution-" + execution.getId() + "-"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".json";
        Path path = tracesDir.resolve(file);
        String json = masker.mask(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(trace));
        Files.writeString(path, json, StandardCharsets.UTF_8);
        return path.toString();
    }

    public Path getTracesDir() { return tracesDir; }
}
