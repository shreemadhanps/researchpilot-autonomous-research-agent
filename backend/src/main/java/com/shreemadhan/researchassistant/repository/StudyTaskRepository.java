package com.shreemadhan.researchassistant.repository;

import com.shreemadhan.researchassistant.entity.StudyTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface StudyTaskRepository extends JpaRepository<StudyTask, Long> {
    List<StudyTask> findAllByOrderByDueDateAsc();
    List<StudyTask> findByCompletedFalseAndDueDateBetweenOrderByDueDateAsc(LocalDateTime from, LocalDateTime to);
    List<StudyTask> findByCompletedFalseAndReminderGeneratedFalseAndDueDateBetween(LocalDateTime from, LocalDateTime to);
    long countByCompletedFalseAndDueDateAfter(LocalDateTime after);
    long countByCompletedTrue();
}
