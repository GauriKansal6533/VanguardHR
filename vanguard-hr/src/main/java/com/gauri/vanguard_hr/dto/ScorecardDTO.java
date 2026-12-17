package com.gauri.vanguard_hr.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ScorecardDTO(
        Long id,
        Long evaluationId,
        String status,
        Integer overallRating,
        Integer communication,
        Integer technicalDepth,
        List<String> strengths,
        List<String> concerns,
        String recommendation,
        String summary,
        int answerCount,
        int durationSeconds,
        String createdBy,
        LocalDateTime createdAt) {
}