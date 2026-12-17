package com.gauri.vanguard_hr.dto;

public record ImportItemDTO(
        Long id,
        String fileName,
        String stage,
        String candidateName,
        Long candidateId,
        Long evaluationId,
        String message) {
}