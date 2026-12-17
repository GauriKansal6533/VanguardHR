package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.InterviewScorecard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewScorecardRepository extends JpaRepository<InterviewScorecard, Long> {

    Optional<InterviewScorecard> findOneById(Long id);

    List<InterviewScorecard> findTop5ByEvaluationIdOrderByIdDesc(Long evaluationId);
}