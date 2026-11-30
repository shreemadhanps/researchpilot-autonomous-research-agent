package com.shreemadhan.researchassistant.entity;

/** Life-cycle status of an agent run. */
public enum ExecutionStatus {
    PENDING, RUNNING, COMPLETED, COMPLETED_WITH_WARNINGS, FAILED, STOPPED, KILLED, TIMED_OUT
}
