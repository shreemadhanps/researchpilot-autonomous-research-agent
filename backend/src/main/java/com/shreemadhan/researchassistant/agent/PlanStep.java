package com.shreemadhan.researchassistant.agent;

/** One step of the agent's plan and the tool selected for it ("internal" = no external tool). */
public record PlanStep(int number, String name, String toolName) {
}
