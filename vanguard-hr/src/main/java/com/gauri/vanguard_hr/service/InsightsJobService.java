package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.InsightsInput;
import com.gauri.vanguard_hr.dto.InsightsResult;
import com.gauri.vanguard_hr.dto.NotificationEvent;
import com.gauri.vanguard_hr.model.ActivityType;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.InsightsStatus;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;

@Service
public class InsightsJobService {

    private static final Logger log = LoggerFactory.getLogger(InsightsJobService.class);
    private static final int MAX_ATTEMPTS = 3;
    private static final long RETRY_DELAY_MS = 4000;

    private final InsightsGenerationService generationService;
    private final EvaluationRecordRepository evaluationRecordRepository;
    private final ActivityService activityService;
    private final NotificationService notificationService;
    private final TransactionTemplate transactionTemplate;

    public InsightsJobService(InsightsGenerationService generationService,
                              EvaluationRecordRepository evaluationRecordRepository,
                              ActivityService activityService,
                              NotificationService notificationService,
                              PlatformTransactionManager transactionManager) {
        this.generationService = generationService;
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.activityService = activityService;
        this.notificationService = notificationService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /** Runs on the ai- worker pool, as the organization that asked for it, and sends a notification when done. */
    @Async("aiTaskExecutor")
    public void generate(Long evaluationId) {
        Long organizationId = TenantContext.get();

        InsightsInput input = transactionTemplate.execute(status ->
                evaluationRecordRepository.findOneById(evaluationId).map(this::toInput).orElse(null));
        if (input == null) {
            return; // deleted before the work started
        }

        InsightsResult result = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS && result == null; attempt++) {
            try {
                result = generationService.generate(input);
                        } catch (ResumeInjectionBlockedException e) {
                log.warn("Doorman blocked resume injection for evaluation {}. No retry performed.",
                        evaluationId);
                break;
            } catch (Exception e) {
                log.warn("Insights attempt {} of {} failed for evaluation {}: {}",
                        attempt, MAX_ATTEMPTS, evaluationId, e.getMessage());
                if (attempt < MAX_ATTEMPTS && !pause(RETRY_DELAY_MS * attempt)) {
                    break;
                }
            }
        }

        store(evaluationId, organizationId, result);
    }

    private InsightsInput toInput(EvaluationRecord record) {
        return new InsightsInput(
                record.getJobProfile().getTitle(),
                record.getJobProfile().getDescription(),
                new ArrayList<>(record.getMatchedSkills()),
                new ArrayList<>(record.getMissingSkills()),
                (int) Math.round(record.getMatchScore() * 100),
                record.getCandidate().getResumeText());
    }

    private void store(Long evaluationId, Long organizationId, InsightsResult result) {
        String candidateName = transactionTemplate.execute(status -> {
            EvaluationRecord record = evaluationRecordRepository.findOneById(evaluationId).orElse(null);
            if (record == null) {
                return null;
            }
            if (result != null) {
                record.setInsightSummary(result.summary());
                record.setInsightStandout(result.standout());
                record.setInsightStrengths(String.join("\n", result.strengths()));
                record.setInsightRisks(String.join("\n", result.risks()));
                record.setInsightsStatus(InsightsStatus.READY);
                activityService.record(record, ActivityType.INSIGHTS_GENERATED, "AI insights generated");
            } else {
                record.setInsightsStatus(InsightsStatus.FAILED);
                activityService.record(record, ActivityType.INSIGHTS_FAILED, "AI insight generation failed");
            }
            evaluationRecordRepository.save(record);
            return record.getCandidate().getName();
        });

        if (candidateName == null || organizationId == null) {
            return;
        }

        if (result != null) {
            log.info("AI insights ready for evaluation {}", evaluationId);
            notificationService.publish(organizationId, new NotificationEvent(
                    "insights-ready", "success", "AI insights are ready for " + candidateName, evaluationId));
        } else {
            notificationService.publish(organizationId, new NotificationEvent(
                    "insights-failed", "error", "Could not write AI insights for " + candidateName, evaluationId));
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