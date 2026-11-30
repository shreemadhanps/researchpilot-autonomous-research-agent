package com.shreemadhan.researchassistant.repository;

import com.shreemadhan.researchassistant.entity.ResearchReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ResearchReportRepository extends JpaRepository<ResearchReport, Long> {
    List<ResearchReport> findAllByOrderByCreatedAtDesc();

    @Modifying
    @Query("update ResearchReport r set r.topic = null where r.topic.id = :topicId")
    int clearTopic(@Param("topicId") Long topicId);
}
