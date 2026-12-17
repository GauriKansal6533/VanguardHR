package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.ImportItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ImportItemRepository extends JpaRepository<ImportItem, Long> {

    Optional<ImportItem> findOneById(Long id);

    List<ImportItem> findByBatchIdOrderByIdAsc(Long batchId);
}