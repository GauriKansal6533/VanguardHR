package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.ActivityEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ActivityEntryRepository extends JpaRepository<ActivityEntry, Long> {

    List<ActivityEntry> findByEvaluationIdOrderByCreatedAtDescIdDesc(Long evaluationId);

    List<ActivityEntry> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
}