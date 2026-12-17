package com.gauri.vanguard_hr.dto;

import java.util.List;
import java.util.Map;

public record AnalyticsDTO(
        int totalCandidates,
        int totalEvaluations,
        int activePipeline,
        int hired,
        int rejected,
        double averageScorePercent,
        Double averageDaysToHire,
        List<FunnelStep> funnel,
        List<SkillStat> skills,
        List<JobHires> daysToHireByJob,
        List<String> heatmapSkills,
        List<HeatmapRow> heatmap) {

    public record FunnelStep(String stage, String label, int count, double percentOfApplied) {
    }

    public record SkillStat(String skill, int evaluated, int matched, double percentMatched) {
    }

    public record JobHires(String jobTitle, int hires, double averageDays) {
    }

    /** percentMissing has an entry only for skills that this job actually asks for. */
    public record HeatmapRow(String jobTitle, int evaluated, Map<String, Integer> percentMissing) {
    }
}