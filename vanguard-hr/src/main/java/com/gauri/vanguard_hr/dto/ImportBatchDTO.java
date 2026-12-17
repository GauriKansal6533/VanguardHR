package com.gauri.vanguard_hr.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ImportBatchDTO(
        Long id,
        Long jobProfileId,
        String jobProfileTitle,
        int totalFiles,
        int imported,
        int skipped,
        int failed,
        boolean finished,
        String createdBy,
        LocalDateTime createdAt,
        List<ImportItemDTO> items) {
}