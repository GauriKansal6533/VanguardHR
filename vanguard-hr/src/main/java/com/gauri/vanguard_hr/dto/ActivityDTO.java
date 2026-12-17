package com.gauri.vanguard_hr.dto;

import com.gauri.vanguard_hr.model.ActivityEntry;

import java.time.LocalDateTime;

public record ActivityDTO(
        Long id,
        Long evaluationId,
        String eventType,
        String candidateName,
        String jobProfileTitle,
        String detail,
        String actor,
        LocalDateTime createdAt) {

    public static ActivityDTO from(ActivityEntry entry) {
        return new ActivityDTO(
                entry.getId(),
                entry.getEvaluationId(),
                entry.getEventType().name(),
                entry.getCandidateName(),
                entry.getJobProfileTitle(),
                entry.getDetail(),
                entry.getActor(),
                entry.getCreatedAt());
    }
}