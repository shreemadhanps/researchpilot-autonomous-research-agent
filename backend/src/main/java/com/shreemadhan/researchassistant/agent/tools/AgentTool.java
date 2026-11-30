package com.shreemadhan.researchassistant.agent.tools;

/**
 * Marker interface for everything the agent is allowed to use.
 * Each tool is a Spring bean with a unique name. The ToolRegistry collects them.
 */
public interface AgentTool {

    /** Unique name used in plans and logs, e.g. "arxiv_search". */
    String name();

    /** Human-readable description (shown on the Agent Monitoring page). */
    String description();

    /** Destructive tools (delete / overwrite / send / pay) are refused by the ToolRegistry. */
    default boolean destructive() {
        return false;
    }
}
