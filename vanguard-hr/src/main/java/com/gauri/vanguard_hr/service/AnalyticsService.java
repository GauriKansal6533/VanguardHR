package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.AnalyticsDTO;
import com.gauri.vanguard_hr.model.ActivityEntry;
import com.gauri.vanguard_hr.model.ActivityType;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.EvaluationStatus;
import com.gauri.vanguard_hr.repository.ActivityEntryRepository;
import com.gauri.vanguard_hr.repository.CandidateRepository;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private static final List<EvaluationStatus> FUNNEL = List.of(
            EvaluationStatus.APPLIED,
            EvaluationStatus.SCREENING,
            EvaluationStatus.INTERVIEWING,
            EvaluationStatus.OFFERED,
            EvaluationStatus.HIRED
    );

    private final EvaluationRecordRepository evaluationRecordRepository;
    private final CandidateRepository candidateRepository;
    private final ActivityEntryRepository activityEntryRepository;

    public AnalyticsService(
            EvaluationRecordRepository evaluationRecordRepository,
            CandidateRepository candidateRepository,
            ActivityEntryRepository activityEntryRepository) {
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.candidateRepository = candidateRepository;
        this.activityEntryRepository = activityEntryRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsDTO build() {
        List<EvaluationRecord> evaluations = evaluationRecordRepository.findAll();
        int total = evaluations.size();

        int active = 0;
        int hired = 0;
        int rejected = 0;
        double scoreSum = 0;

        for (EvaluationRecord evaluation : evaluations) {
            scoreSum += evaluation.getMatchScore();

            switch (evaluation.getStatus()) {
                case SCREENING, INTERVIEWING, OFFERED -> active++;
                case HIRED -> hired++;
                case REJECTED -> rejected++;
                default -> {
                }
            }
        }

        HireTimes hireTimes = hireTimes(evaluations);
        Heatmap heatmap = heatmap(evaluations);

        return new AnalyticsDTO(
                (int) candidateRepository.count(),
                total,
                active,
                hired,
                rejected,
                total == 0 ? 0 : round1(scoreSum / total * 100),
                hireTimes.average(),
                funnel(evaluations, total),
                skillStats(evaluations),
                hireTimes.byJob(),
                heatmap.skills(),
                heatmap.rows()
        );
    }

    /** Where each candidate is now. Rejected candidates are excluded from later steps. */
    private List<AnalyticsDTO.FunnelStep> funnel(
            List<EvaluationRecord> evaluations, int total) {

        List<AnalyticsDTO.FunnelStep> steps = new ArrayList<>();

        for (int i = 0; i < FUNNEL.size(); i++) {
            final int index = i;

            long count = i == 0
                    ? total
                    : evaluations.stream()
                            .filter(e -> e.getStatus() != EvaluationStatus.REJECTED
                                    && FUNNEL.indexOf(e.getStatus()) >= index)
                            .count();

            steps.add(new AnalyticsDTO.FunnelStep(
                    FUNNEL.get(i).name(),
                    FUNNEL.get(i).getLabel(),
                    (int) count,
                    total == 0 ? 0 : round1(count * 100.0 / total)
            ));
        }

        return steps;
    }

    private List<AnalyticsDTO.SkillStat> skillStats(
            List<EvaluationRecord> evaluations) {

        Map<String, int[]> counts = new HashMap<>();

        for (EvaluationRecord evaluation : evaluations) {
            for (String skill : evaluation.getMatchedSkills()) {
                int[] c = counts.computeIfAbsent(skill, k -> new int[2]);
                c[0]++;
                c[1]++;
            }

            for (String skill : evaluation.getMissingSkills()) {
                counts.computeIfAbsent(skill, k -> new int[2])[0]++;
            }
        }

        return counts.entrySet().stream()
                .map(entry -> new AnalyticsDTO.SkillStat(
                        entry.getKey(),
                        entry.getValue()[0],
                        entry.getValue()[1],
                        round1(entry.getValue()[1] * 100.0 / entry.getValue()[0])
                ))
                .sorted(Comparator
                        .comparingInt(AnalyticsDTO.SkillStat::evaluated).reversed()
                        .thenComparing(AnalyticsDTO.SkillStat::skill))
                .limit(12)
                .toList();
    }

    private record HireTimes(
            Double average,
            List<AnalyticsDTO.JobHires> byJob) {
    }

    /** Days from evaluation to hiring, based on the activity log. */
    private HireTimes hireTimes(List<EvaluationRecord> evaluations) {
        String hiredSuffix = "to " + EvaluationStatus.HIRED.getLabel();

        Map<Long, LocalDateTime> hiredAt = new HashMap<>();

        for (ActivityEntry entry : activityEntryRepository.findAll()) {
            if (entry.getEventType() == ActivityType.STAGE_CHANGED
                    && entry.getDetail() != null
                    && entry.getDetail().endsWith(hiredSuffix)) {

                hiredAt.merge(
                        entry.getEvaluationId(),
                        entry.getCreatedAt(),
                        (a, b) -> a.isAfter(b) ? a : b
                );
            }
        }

        List<Double> all = new ArrayList<>();
        Map<String, List<Double>> byJob = new TreeMap<>();

        for (EvaluationRecord evaluation : evaluations) {
            LocalDateTime when = hiredAt.get(evaluation.getId());

            if (evaluation.getStatus() != EvaluationStatus.HIRED
                    || when == null
                    || evaluation.getCreatedAt() == null) {
                continue;
            }

            double days = Duration.between(
                    evaluation.getCreatedAt(), when
            ).toMinutes() / 1440.0;

            if (days < 0) {
                continue;
            }

            all.add(days);

            byJob.computeIfAbsent(
                    evaluation.getJobProfile().getTitle(),
                    k -> new ArrayList<>()
            ).add(days);
        }

        Double average = all.isEmpty()
                ? null
                : round1(all.stream()
                        .mapToDouble(Double::doubleValue)
                        .average()
                        .orElse(0));

        List<AnalyticsDTO.JobHires> jobs = byJob.entrySet().stream()
                .map(entry -> new AnalyticsDTO.JobHires(
                        entry.getKey(),
                        entry.getValue().size(),
                        round1(entry.getValue().stream()
                                .mapToDouble(Double::doubleValue)
                                .average()
                                .orElse(0))
                ))
                .toList();

        return new HireTimes(average, jobs);
    }

    private record Heatmap(
            List<String> skills,
            List<AnalyticsDTO.HeatmapRow> rows) {
    }

    /** For each job, the share of evaluated candidates missing each skill. */
    private Heatmap heatmap(List<EvaluationRecord> evaluations) {
        Map<String, Integer> missingTotals = new HashMap<>();

        evaluations.forEach(e ->
                e.getMissingSkills().forEach(
                        skill -> missingTotals.merge(skill, 1, Integer::sum)
                )
        );

        List<String> skills = missingTotals.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue()
                        .reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(12)
                .map(Map.Entry::getKey)
                .toList();

        Map<String, List<EvaluationRecord>> byJob = evaluations.stream()
                .collect(Collectors.groupingBy(
                        e -> e.getJobProfile().getTitle(),
                        TreeMap::new,
                        Collectors.toList()
                ));

        List<AnalyticsDTO.HeatmapRow> rows = new ArrayList<>();

        byJob.forEach((job, jobEvaluations) -> {
            Map<String, Integer> percentMissing = new LinkedHashMap<>();

            for (String skill : skills) {
                boolean asked = jobEvaluations.stream()
                        .anyMatch(e ->
                                e.getMatchedSkills().contains(skill)
                                || e.getMissingSkills().contains(skill)
                        );

                if (asked) {
                    long missing = jobEvaluations.stream()
                            .filter(e -> e.getMissingSkills().contains(skill))
                            .count();

                    percentMissing.put(
                            skill,
                            (int) Math.round(
                                    missing * 100.0 / jobEvaluations.size()
                            )
                    );
                }
            }

            rows.add(new AnalyticsDTO.HeatmapRow(
                    job,
                    jobEvaluations.size(),
                    percentMissing
            ));
        });

        return new Heatmap(skills, rows);
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}