package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.ImportBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ImportBatchRepository extends JpaRepository<ImportBatch, Long> {

    Optional<ImportBatch> findOneById(Long id);

    List<ImportBatch> findTop5ByOrderByIdDesc();
}