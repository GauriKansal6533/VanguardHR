package com.gauri.vanguard_hr.dto;

import java.util.List;

/** Everything the model is shown. Copied out of the database so the AI call happens outside a transaction. */
public record InsightsInput(
        String jobTitle,
        String jobDescription,
        List<String> matchedSkills,
        List<String> missingSkills,
        int scorePercent,
        String resumeText) {
}