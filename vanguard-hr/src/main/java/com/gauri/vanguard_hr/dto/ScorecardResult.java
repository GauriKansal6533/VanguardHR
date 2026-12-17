package com.gauri.vanguard_hr.dto;

import java.util.List;

/** The JSON object the model returns for a scorecard. */
public record ScorecardResult(
        Integer overallRating,
        Integer communication,
        Integer technicalDepth,
        List<String> strengths,
        List<String> concerns,
        String recommendation,
        String summary) {
}