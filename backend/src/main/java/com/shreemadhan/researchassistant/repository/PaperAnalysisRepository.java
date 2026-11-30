package com.shreemadhan.researchassistant.repository;

import com.shreemadhan.researchassistant.entity.PaperAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaperAnalysisRepository extends JpaRepository<PaperAnalysis, Long> {
    Optional<PaperAnalysis> findByPaperId(Long paperId);
    List<PaperAnalysis> findAllByOrderByCreatedAtDesc();
    List<PaperAnalysis> findByCreatedAtAfterOrderByCreatedAtDesc(LocalDateTime after);
}
