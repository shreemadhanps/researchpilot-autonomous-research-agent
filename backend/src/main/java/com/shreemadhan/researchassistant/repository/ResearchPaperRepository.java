package com.shreemadhan.researchassistant.repository;

import com.shreemadhan.researchassistant.entity.ResearchPaper;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ResearchPaperRepository extends JpaRepository<ResearchPaper, Long> {
    boolean existsByExternalId(String externalId);
    boolean existsByTitleKey(String titleKey);
    Optional<ResearchPaper> findByExternalId(String externalId);
    List<ResearchPaper> findAllByOrderBySavedAtDesc();
    List<ResearchPaper> findTop5ByOrderBySavedAtDesc();
    List<ResearchPaper> findBySavedAtAfterOrderBySavedAtDesc(LocalDateTime after);
    List<ResearchPaper> findByIdIn(List<Long> ids);
    long countByAnalysedTrue();

    @Modifying
    @Query("update ResearchPaper p set p.topic = null where p.topic.id = :topicId")
    int clearTopic(@Param("topicId") Long topicId);
}
