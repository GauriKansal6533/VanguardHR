package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.NotificationEvent;
import com.gauri.vanguard_hr.dto.ScorecardInput;
import com.gauri.vanguard_hr.dto.ScorecardResult;
import com.gauri.vanguard_hr.model.ActivityType;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.InterviewScorecard;
import com.gauri.vanguard_hr.model.ScorecardStatus;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.repository.InterviewScorecardRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ScorecardJobService {

    private static final Logger log = LoggerFactory.getLogger(ScorecardJobService.class);
    private static final int MAX_ATTEMPTS = 3;
    private static final long RETRY_DELAY_MS = 4000;

    private final ScorecardGenerationService generationService;
    private final InterviewScorecardRepository scorecardRepository;
    private final EvaluationRecordRepository evaluationRecordRepository;
    private final ActivityService activityService;
    private final NotificationService notificationService;
    private final TransactionTemplate transactionTemplate;

    public ScorecardJobService(ScorecardGenerationService generationService,
                               InterviewScorecardRepository scorecardRepository,
                               EvaluationRecordRepository evaluationRecordRepository,
                               ActivityService activityService,
                               NotificationService notificationService,
                               PlatformTransactionManager transactionManager) {
        this.generationService = generationService;
        this.scorecardRepository = scorecardRepository;
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.activityService = activityService;
        this.notificationService = notificationService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /** Runs on the ai- worker pool, as the organization that finished the interview. */
    @Async("aiTaskExecutor")
    public void generate(Long scorecardId, Long evaluationId, ScorecardInput input) {
        Long organizationId = TenantContext.get();
        ScorecardResult result = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS && result == null; attempt++) {
            try {
                result = generationService.generate(input);
            } catch (Exception e) {
                log.warn("Scorecard attempt {} of {} failed for evaluation {}: {}",
                        attempt, MAX_ATTEMPTS, evaluationId, e.getMessage());
                if (attempt < MAX_ATTEMPTS && !pause(RETRY_DELAY_MS * attempt)) {
                    break;
                }
            }
        }

        store(scorecardId, evaluationId, organizationId, result);
    }

    private void store(Long scorecardId, Long evaluationId, Long organizationId, ScorecardResult result) {
        String candidateName = transactionTemplate.execute(status -> {
            InterviewScorecard card = scorecardRepository.findOneById(scorecardId).orElse(null);
            EvaluationRecord evaluation = evaluationRecordRepository.findOneById(evaluationId).orElse(null);
            if (card == null || evaluation == null) {
                return null;
            }
            if (result != null) {
                card.setOverallRating(result.overallRating());
                card.setCommunication(result.communication());
                card.setTechnicalDepth(result.technicalDepth());
                card.setStrengths(String.join("\n", result.strengths()));
                card.setConcerns(String.join("\n", result.concerns()));
                card.setRecommendation(result.recommendation());
                card.setSummary(result.summary());
                card.setStatus(ScorecardStatus.READY);
                activityService.record(evaluation, ActivityType.SCORECARD_GENERATED, "Interview scorecard generated");
            } else {
                card.setStatus(ScorecardStatus.FAILED);
                activityService.record(evaluation, ActivityType.SCORECARD_FAILED, "Interview scorecard generation failed");
            }
            scorecardRepository.save(card);
            return evaluation.getCandidate().getName();
        });

        if (candidateName == null || organizationId == null) {
            return;
        }

        if (result != null) {
            log.info("Interview scorecard ready for evaluation {}", evaluationId);
            notificationService.publish(organizationId, new NotificationEvent(
                    "scorecard-ready", "success",
                    "Interview scorecard is ready for " + candidateName, evaluationId));
        } else {
            notificationService.publish(organizationId, new NotificationEvent(
                    "scorecard-failed", "error",
                    "Could not write the interview scorecard for " + candidateName, evaluationId));
        }
    }

    /** Returns false if the thread was interrupted. */
    private boolean pause(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}