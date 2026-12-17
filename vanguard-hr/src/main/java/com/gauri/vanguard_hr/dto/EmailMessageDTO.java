package com.gauri.vanguard_hr.dto;

import java.time.LocalDateTime;

public record EmailMessageDTO(
        Long id,
        String direction,
        String fromAddress,
        String toAddress,
        String subject,
        String body,
        LocalDateTime receivedAt,
        boolean matched,
        Long candidateId,
        String candidateName,
        Long evaluationId) {
}