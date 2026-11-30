package com.shreemadhan.researchassistant.agent;

import com.shreemadhan.researchassistant.agent.tools.AgentTool;
import com.shreemadhan.researchassistant.exception.ToolBlockedException;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * The list of tools the agent may use (an allow-list).
 * Spring injects every AgentTool bean. A destructive tool makes the application refuse to start,
 * so the agent can never be given the ability to delete data, send messages or spend money.
 */
@Component
public class ToolRegistry {

    /** Tool info for the monitoring page. */
    public record ToolInfo(String name, String description) {
    }

    private final Map<String, AgentTool> tools = new LinkedHashMap<>();

    public ToolRegistry(List<AgentTool> allTools) {
        for (AgentTool t : allTools) {
            if (t.destructive()) {
                throw new IllegalStateException("Destructive tool '" + t.name() + "' is not allowed for the agent");
            }
            if (tools.put(t.name(), t) != null) {
                throw new IllegalStateException("Duplicate tool name: " + t.name());
            }
        }
    }

    /** Returns the tool or refuses the call if it is not on the allow-list. */
    public AgentTool require(String name) {
        AgentTool t = tools.get(name);
        if (t == null) throw new ToolBlockedException("Tool '" + name + "' is not registered / not allowed");
        return t;
    }

    public boolean has(String name) {
        return tools.containsKey(name);
    }

    public List<ToolInfo> describe() {
        List<ToolInfo> list = new ArrayList<>();
        tools.values().forEach(t -> list.add(new ToolInfo(t.name(), t.description())));
        return list;
    }
}
