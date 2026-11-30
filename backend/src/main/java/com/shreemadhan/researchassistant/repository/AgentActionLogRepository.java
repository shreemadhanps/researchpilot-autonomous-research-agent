package com.shreemadhan.researchassistant.repository;

import com.shreemadhan.researchassistant.entity.AgentActionLog;
import com.shreemadhan.researchassistant.entity.LogStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentActionLogRepository extends JpaRepository<AgentActionLog, Long> {
    List<AgentActionLog> findByExecutionIdOrderByIdAsc(Long executionId);
    List<AgentActionLog> findAllByOrderByIdDesc(Pageable pageable);
    List<AgentActionLog> findByStatusInOrderByIdDesc(List<LogStatus> statuses, Pageable pageable);
    List<AgentActionLog> findByToolNameNotNullOrderByIdDesc(Pageable pageable);
}
