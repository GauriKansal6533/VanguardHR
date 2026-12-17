package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.exception.BadRequestException;
import com.gauri.vanguard_hr.exception.ConflictException;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.ActivityType;
import com.gauri.vanguard_hr.model.Candidate;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.EvaluationStatus;
import com.gauri.vanguard_hr.model.JobProfile;
import com.gauri.vanguard_hr.model.QuestionsStatus;
import com.gauri.vanguard_hr.repository.CandidateRepository;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.repository.JobProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class EvaluationService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationService.class);

    public static final double TEXT_WEIGHT = 0.6;
    public static final double SKILL_WEIGHT = 0.4;

    @Autowired private CandidateRepository candidateRepository;
    @Autowired private JobProfileRepository jobProfileRepository;
    @Autowired private EvaluationRecordRepository evaluationRecordRepository;
    @Autowired private TextSimilarityService textSimilarityService;
    @Autowired private SkillMatchingService skillMatchingService;
    @Autowired private QuestionJobService questionJobService;
    @Autowired private ActivityService activityService;

    /** Scores the candidate at once. The interview questions are written in the background. */
    public EvaluationRecord evaluate(Long candidateId, Long jobProfileId) {
        return evaluate(candidateId, jobProfileId, null);
    }

    /**
     * Scores the candidate at once. When ready made questions are passed in, as the demo data does,
     * they are stored straight away and nothing is sent to the AI model.
     */
    public EvaluationRecord evaluate(Long candidateId, Long jobProfileId, List<String> readyQuestions) {
        EvaluationRecord saved = createEvaluation(candidateId, jobProfileId, readyQuestions);
        if (saved.getQuestionsStatus() == QuestionsStatus.PENDING) {
            requestQuestions(saved);
        }
        return saved;
    }

    /** Scores and stores the evaluation without starting any AI work. The caller decides how questions are written. */
    public EvaluationRecord createEvaluation(Long candidateId, Long jobProfileId, List<String> readyQuestions) {
        Candidate candidate = candidateRepository.findOneById(candidateId)
                .orElseThrow(() -> new NotFoundException("Candidate not found."));
        JobProfile jobProfile = jobProfileRepository.findOneById(jobProfileId)
                .orElseThrow(() -> new NotFoundException("Job profile not found."));

        double textSimilarity = textSimilarityService.computeCosineSimilarity(
                candidate.getResumeText(), jobProfile.getDescription());

        SkillMatchingService.SkillMatchResult skillResult =
                skillMatchingService.matchSkills(jobProfile.getRequiredSkills(), candidate.getResumeText());

        double skillCoverage = skillResult.overlapRatio();
        double finalScore = (TEXT_WEIGHT * textSimilarity) + (SKILL_WEIGHT * skillCoverage);

        boolean hasReadyQuestions = readyQuestions != null && !readyQuestions.isEmpty();

        EvaluationRecord record = new EvaluationRecord();
        record.setCandidate(candidate);
        record.setJobProfile(jobProfile);
        record.setMatchScore(finalScore);
        record.setTextSimilarity(textSimilarity);
        record.setSkillCoverage(skillCoverage);
        record.setMatchedSkills(skillResult.matchedSkills());
        record.setMissingSkills(skillResult.missingSkills());
        record.setSkillGapSummary(buildSkillGapSummary(skillResult));
        record.setGeneratedQuestions(hasReadyQuestions ? new ArrayList<>(readyQuestions) : new ArrayList<>());
        record.setQuestionsStatus(hasReadyQuestions ? QuestionsStatus.READY : QuestionsStatus.PENDING);

        EvaluationRecord saved = evaluationRecordRepository.save(record);
        activityService.record(saved, ActivityType.EVALUATED,
                "Evaluated for " + jobProfile.getTitle() + ", match score " + Math.round(finalScore * 100) + "%");
        return saved;
    }

    /** Starts question generation again for an evaluation whose questions failed. */
    public EvaluationRecord retryQuestions(Long id) {
        EvaluationRecord record = evaluationRecordRepository.findOneById(id)
                .orElseThrow(() -> new NotFoundException("Evaluation not found."));
        if (record.getQuestionsStatus() != QuestionsStatus.FAILED) {
            throw new ConflictException("Questions can only be retried after a failure.");
        }
        record.setQuestionsStatus(QuestionsStatus.PENDING);
        EvaluationRecord saved = evaluationRecordRepository.save(record);
        requestQuestions(saved);
        return saved;
    }

    /** Changes the pipeline stage and/or the recruiter notes, and records what changed. */
    @Transactional
    public EvaluationRecord updateDecision(Long id, String status, String notes) {
        EvaluationRecord record = evaluationRecordRepository.findOneById(id)
                .orElseThrow(() -> new NotFoundException("Evaluation not found."));

        if (status != null) {
            EvaluationStatus newStatus;
            try {
                newStatus = EvaluationStatus.valueOf(status);
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Unknown pipeline stage.");
            }
            EvaluationStatus oldStatus = record.getStatus();
            if (newStatus != oldStatus) {
                record.setStatus(newStatus);
                activityService.record(record, ActivityType.STAGE_CHANGED,
                        "Moved from " + oldStatus.getLabel() + " to " + newStatus.getLabel());
            }
        }

        if (notes != null && !notes.equals(Objects.toString(record.getRecruiterNotes(), ""))) {
            record.setRecruiterNotes(notes);
            activityService.record(record, ActivityType.NOTES_UPDATED, "Notes updated");
        }

        return evaluationRecordRepository.save(record);
    }

    private void requestQuestions(EvaluationRecord record) {
        try {
            questionJobService.generate(
                    record.getId(), record.getJobProfile().getTitle(), record.getSkillGapSummary());
        } catch (TaskRejectedException e) {
            log.warn("The AI queue is full. Marking evaluation {} as failed.", record.getId());
            record.setQuestionsStatus(QuestionsStatus.FAILED);
            evaluationRecordRepository.save(record);
        }
    }

    private String buildSkillGapSummary(SkillMatchingService.SkillMatchResult result) {
        if (result.missingSkills().isEmpty()) {
            return "Candidate matches all required skills: " + String.join(", ", result.matchedSkills()) + ".";
        }
        return "Candidate matches: " + String.join(", ", result.matchedSkills())
                + ". Missing: " + String.join(", ", result.missingSkills()) + ".";
    }
}