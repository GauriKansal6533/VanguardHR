package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.ScorecardInput;
import com.gauri.vanguard_hr.dto.TranscriptLine;
import com.gauri.vanguard_hr.exception.BadRequestException;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.InterviewScorecard;
import com.gauri.vanguard_hr.model.ScorecardStatus;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.repository.InterviewScorecardRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ScorecardService {

    private static final Logger log = LoggerFactory.getLogger(ScorecardService.class);
    private static final int MAX_LINES = 400;
    private static final int MAX_LINE_CHARS = 1000;

    private final EvaluationRecordRepository evaluationRecordRepository;
    private final InterviewScorecardRepository scorecardRepository;
    private final ScorecardJobService jobService;

    public ScorecardService(EvaluationRecordRepository evaluationRecordRepository,
                            InterviewScorecardRepository scorecardRepository,
                            ScorecardJobService jobService) {
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.scorecardRepository = scorecardRepository;
        this.jobService = jobService;
    }

    /** Validates the transcript, saves a pending scorecard, and starts writing it in the background. */
    public InterviewScorecard create(Long evaluationId, List<TranscriptLine> transcript, Integer durationSeconds) {
        EvaluationRecord evaluation = evaluationRecordRepository.findOneById(evaluationId)
                .orElseThrow(() -> new NotFoundException("Evaluation not found."));

        if (transcript == null || transcript.isEmpty()) {
            throw new BadRequestException("The transcript is empty.");
        }
        if (transcript.size() > MAX_LINES) {
            throw new BadRequestException("The transcript is too long.");
        }

        StringBuilder text = new StringBuilder();
        int answers = 0;
        for (TranscriptLine line : transcript) {
            if (line == null || line.text() == null || line.speaker() == null) {
                continue;
            }
            String speaker = line.speaker().trim().toUpperCase();
            if (!speaker.equals("INTERVIEWER") && !speaker.equals("CANDIDATE")) {
                continue;
            }
            String content = line.text().trim();
            if (content.isEmpty()) {
                continue;
            }
            if (content.length() > MAX_LINE_CHARS) {
                content = content.substring(0, MAX_LINE_CHARS);
            }
            text.append(speaker).append(": ").append(content).append('\n');
            if (speaker.equals("CANDIDATE")) {
                answers++;
            }
        }
        if (answers == 0) {
            throw new BadRequestException("The transcript has no candidate answers to assess.");
        }

        InterviewScorecard card = new InterviewScorecard();
        card.setEvaluationId(evaluationId);
        card.setAnswerCount(answers);
        card.setDurationSeconds(durationSeconds == null ? 0 : Math.max(0, Math.min(14400, durationSeconds)));
        card.setCreatedBy(currentUser());
        InterviewScorecard saved = scorecardRepository.save(card);

        ScorecardInput input = new ScorecardInput(
                evaluation.getJobProfile().getTitle(),
                new ArrayList<>(evaluation.getMatchedSkills()),
                new ArrayList<>(evaluation.getMissingSkills()),
                text.toString(),
                answers);

        try {
            jobService.generate(saved.getId(), evaluationId, input);
        } catch (TaskRejectedException e) {
            log.warn("The AI queue is full. Marking scorecard {} as failed.", saved.getId());
            saved.setStatus(ScorecardStatus.FAILED);
            saved = scorecardRepository.save(saved);
        }
        return saved;
    }

    private String currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return "system";
        }
        return authentication.getName();
    }
}