package com.shreemadhan.researchassistant.repository;

import com.shreemadhan.researchassistant.entity.ResearchTopic;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ResearchTopicRepository extends JpaRepository<ResearchTopic, Long> {
    Optional<ResearchTopic> findByNameIgnoreCase(String name);
    List<ResearchTopic> findByScheduleEnabledTrueAndActiveTrueOrderByNextRunAtAsc();
    List<ResearchTopic> findAllByOrderByNameAsc();
}
