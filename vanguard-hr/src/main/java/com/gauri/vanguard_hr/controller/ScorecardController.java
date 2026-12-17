package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.dto.ScorecardDTO;
import com.gauri.vanguard_hr.dto.ScorecardRequest;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.InterviewScorecard;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.repository.InterviewScorecardRepository;
import com.gauri.vanguard_hr.service.BlindMasking;
import com.gauri.vanguard_hr.service.ScorecardService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
public class ScorecardController {

    private final ScorecardService scorecardService;
    private final InterviewScorecardRepository scorecardRepository;
    private final EvaluationRecordRepository evaluationRecordRepository;
    private final BlindMasking blindMasking;

    public ScorecardController(ScorecardService scorecardService,
                               InterviewScorecardRepository scorecardRepository,
                               EvaluationRecordRepository evaluationRecordRepository,
                               BlindMasking blindMasking) {
        this.scorecardService = scorecardService;
        this.scorecardRepository = scorecardRepository;
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.blindMasking = blindMasking;
    }

    @PostMapping("/api/evaluations/{id}/scorecard")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ScorecardDTO create(@PathVariable Long id, @RequestBody ScorecardRequest request) {
        InterviewScorecard card = scorecardService.create(id, request.transcript(), request.durationSeconds());
        return toDto(card, candidateName(id));
    }

    @GetMapping("/api/evaluations/{id}/scorecards")
    public List<ScorecardDTO> list(@PathVariable Long id) {
        String name = candidateName(id);
        return scorecardRepository.findTop5ByEvaluationIdOrderByIdDesc(id).stream()
                .map(card -> toDto(card, name))
                .toList();
    }

    private String candidateName(Long evaluationId) {
        return evaluationRecordRepository.findOneById(evaluationId)
                .orElseThrow(() -> new NotFoundException("Evaluation not found."))
                .getCandidate().getName();
    }

    private ScorecardDTO toDto(InterviewScorecard card, String realName) {
        return new ScorecardDTO(
                card.getId(),
                card.getEvaluationId(),
                card.getStatus().name(),
                card.getOverallRating(),
                card.getCommunication(),
                card.getTechnicalDepth(),
                lines(card.getStrengths(), realName),
                lines(card.getConcerns(), realName),
                card.getRecommendation(),
                blindMasking.text(card.getSummary(), realName),
                card.getAnswerCount(),
                card.getDurationSeconds(),
                card.getCreatedBy(),
                card.getCreatedAt());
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