package com.gauri.vanguard_hr.dto;

import java.util.List;

public record ScorecardInput(
        String jobTitle,
        List<String> matchedSkills,
        List<String> missingSkills,
        String transcript,
        int answerCount) {
}