package com.gauri.vanguard_hr.dto;

import java.util.List;

public record ScorecardRequest(List<TranscriptLine> transcript, Integer durationSeconds) {
}