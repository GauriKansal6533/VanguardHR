package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.dto.EvaluationRecordDTO;
import com.gauri.vanguard_hr.exception.BadRequestException;
import com.gauri.vanguard_hr.exception.ConflictException;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.service.BlindMasking;
import com.gauri.vanguard_hr.service.EvaluationService;
import com.gauri.vanguard_hr.service.InsightsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/evaluations")
public class EvaluationRecordController {

    @Autowired private EvaluationService evaluationService;
    @Autowired private InsightsService insightsService;
    @Autowired private EvaluationRecordRepository evaluationRecordRepository;
    @Autowired private BlindMasking blindMasking;

    @PostMapping
    public EvaluationRecordDTO createEvaluation(@RequestBody Map<String, Long> body) {
        Long candidateId = body.get("candidateId");
        Long jobProfileId = body.get("jobProfileId");
        if (candidateId == null || jobProfileId == null) {
            throw new BadRequestException("Choose a candidate and a job profile.");
        }
        if (evaluationRecordRepository.existsByCandidateIdAndJobProfileId(candidateId, jobProfileId)) {
            throw new ConflictException("This candidate has already been evaluated for that job profile.");
        }
        return toDTO(evaluationService.evaluate(candidateId, jobProfileId));
    }

    @GetMapping
    public List<EvaluationRecordDTO> getAllEvaluations() {
        return evaluationRecordRepository.findAll().stream().map(this::toDTO).toList();
    }

    @PutMapping("/{id}")
    public EvaluationRecordDTO updateEvaluation(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return toDTO(evaluationService.updateDecision(id, body.get("status"), body.get("recruiterNotes")));
    }

    @PostMapping("/{id}/questions/retry")
    public EvaluationRecordDTO retryQuestions(@PathVariable Long id) {
        return toDTO(evaluationService.retryQuestions(id));
    }

    @PostMapping("/{id}/insights")
    public EvaluationRecordDTO requestInsights(@PathVariable Long id) {
        return toDTO(insightsService.request(id));
    }

    private EvaluationRecordDTO toDTO(EvaluationRecord r) {
        Long candidateId = r.getCandidate().getId();
        String realName = r.getCandidate().getName();

        EvaluationRecordDTO dto = new EvaluationRecordDTO();
        dto.setId(r.getId());
        dto.setCandidateId(candidateId);
        dto.setCandidateName(blindMasking.name(candidateId, realName));
        dto.setJobProfileId(r.getJobProfile().getId());
        dto.setJobProfileTitle(r.getJobProfile().getTitle());
        dto.setMatchScore(r.getMatchScore());
        dto.setTextSimilarity(r.getTextSimilarity());
        dto.setSkillCoverage(r.getSkillCoverage());
        dto.setTextWeight(EvaluationService.TEXT_WEIGHT);
        dto.setSkillWeight(EvaluationService.SKILL_WEIGHT);
        dto.setMatchedSkills(r.getMatchedSkills());
        dto.setMissingSkills(r.getMissingSkills());
        dto.setGeneratedQuestions(r.getGeneratedQuestions());
        dto.setQuestionsStatus(r.getQuestionsStatus().name());
        dto.setSkillGapSummary(r.getSkillGapSummary());
        dto.setStatus(r.getStatus().name());
        dto.setRecruiterNotes(blindMasking.text(r.getRecruiterNotes(), realName));
        dto.setCreatedAt(r.getCreatedAt());
        dto.setInsightsStatus(r.getInsightsStatus().name());
        dto.setInsightSummary(blindMasking.text(r.getInsightSummary(), realName));
        dto.setInsightStandout(blindMasking.text(r.getInsightStandout(), realName));
        dto.setInsightStrengths(lines(r.getInsightStrengths(), realName));
        dto.setInsightRisks(lines(r.getInsightRisks(), realName));
        return dto;
    }

    private List<String> lines(String text, String realName) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split("\n"))
                .map(String::trim)
                .filter(line -> !line.isEmpty())
                .map(line -> blindMasking.text(line, realName))
                .toList();
    }
}