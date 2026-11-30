package com.shreemadhan.researchassistant.repository;

import com.shreemadhan.researchassistant.entity.ResearchNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ResearchNoteRepository extends JpaRepository<ResearchNote, Long> {
    List<ResearchNote> findAllByOrderByUpdatedAtDesc();
    List<ResearchNote> findByPaperId(Long paperId);
    long countByCreatedAtAfter(LocalDateTime after);

    @Modifying
    @Query("update ResearchNote n set n.paper = null where n.paper.id = :paperId")
    int unlinkPaper(@Param("paperId") Long paperId);
}
