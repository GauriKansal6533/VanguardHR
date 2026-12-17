package com.gauri.vanguard_hr.dto;

import java.util.List;

/** The JSON object the AI model is asked to return. */
public record InsightsResult(String summary, List<String> strengths, List<String> risks, String standout) {
}