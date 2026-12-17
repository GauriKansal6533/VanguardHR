package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.EvaluationRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface EvaluationRecordRepository extends JpaRepository<EvaluationRecord, Long> {

    Optional<EvaluationRecord> findOneById(Long id);

    boolean existsByCandidateIdAndJobProfileId(Long candidateId, Long jobProfileId);

    @Transactional
    void deleteByCandidateId(Long candidateId);

    @Transactional
    void deleteByJobProfileId(Long jobProfileId);
}