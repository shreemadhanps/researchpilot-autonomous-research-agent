package com.shreemadhan.researchassistant.repository;

import com.shreemadhan.researchassistant.entity.AgentExecution;
import com.shreemadhan.researchassistant.entity.ExecutionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AgentExecutionRepository extends JpaRepository<AgentExecution, Long> {
    List<AgentExecution> findTop20ByOrderByIdDesc();
    Optional<AgentExecution> findFirstByOrderByIdDesc();
    List<AgentExecution> findByStatusIn(List<ExecutionStatus> statuses);
    long countByStartedAtAfter(LocalDateTime after);
    long countByStatus(ExecutionStatus status);

    @Modifying
    @Query("update AgentExecution e set e.topic = null where e.topic.id = :topicId")
    int clearTopic(@Param("topicId") Long topicId);
}
