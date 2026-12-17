package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.NotificationEvent;
import com.gauri.vanguard_hr.model.ActivityType;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.QuestionsStatus;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;

@Service
public class QuestionJobService {

    private static final Logger log = LoggerFactory.getLogger(QuestionJobService.class);
    private static final int MAX_ATTEMPTS = 3;
    private static final long RETRY_DELAY_MS = 4000;

    private final QuestionGenerationService questionGenerationService;
    private final EvaluationRecordRepository evaluationRecordRepository;
    private final ActivityService activityService;
    private final NotificationService notificationService;
    private final TransactionTemplate transactionTemplate;

    public QuestionJobService(QuestionGenerationService questionGenerationService,
                              EvaluationRecordRepository evaluationRecordRepository,
                              ActivityService activityService,
                              NotificationService notificationService,
                              PlatformTransactionManager transactionManager) {
        this.questionGenerationService = questionGenerationService;
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.activityService = activityService;
        this.notificationService = notificationService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /** Runs on the ai- worker pool, as the organization that submitted it, and sends a notification when done. */
    @Async("aiTaskExecutor")
    public void generate(Long evaluationId, String jobTitle, String skillGapSummary) {
        run(evaluationId, jobTitle, skillGapSummary, true);
    }

    /** Writes the questions on the calling thread. Returns true if they were written and stored. */
    public boolean run(Long evaluationId, String jobTitle, String skillGapSummary, boolean notify) {
        Long organizationId = TenantContext.get();
        List<String> questions = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS && questions == null; attempt++) {
            try {
                List<String> result = questionGenerationService.generateQuestions(jobTitle, skillGapSummary);
                if (result.isEmpty()) {
                    throw new IllegalStateException("The model returned no questions.");
                }
                questions = result;
            } catch (Exception e) {
                log.warn("Question attempt {} of {} failed for evaluation {}: {}",
                        attempt, MAX_ATTEMPTS, evaluationId, e.getMessage());
                if (attempt < MAX_ATTEMPTS && !pause(RETRY_DELAY_MS * attempt)) {
                    break;
                }
            }
        }

        store(evaluationId, organizationId, questions, notify);
        return questions != null;
    }

    private void store(Long evaluationId, Long organizationId, List<String> questions, boolean notify) {
        String candidateName = transactionTemplate.execute(status -> {
            EvaluationRecord record = evaluationRecordRepository.findOneById(evaluationId).orElse(null);
            if (record == null) {
                return null; // deleted while the questions were being written
            }
            if (questions != null) {
                record.setGeneratedQuestions(new ArrayList<>(questions));
                record.setQuestionsStatus(QuestionsStatus.READY);
                activityService.record(record, ActivityType.QUESTIONS_GENERATED, "Interview questions generated");
            } else {
                record.setQuestionsStatus(QuestionsStatus.FAILED);
                activityService.record(record, ActivityType.QUESTIONS_FAILED, "Interview question generation failed");
            }
            evaluationRecordRepository.save(record);
            return record.getCandidate().getName();
        });

        if (candidateName == null) {
            return;
        }
        if (questions != null) {
            log.info("Interview questions ready for evaluation {}", evaluationId);
        }
        if (!notify || organizationId == null) {
            return;
        }

        if (questions != null) {
            notificationService.publish(organizationId, new NotificationEvent(
                    "questions-ready", "success",
                    "Interview questions are ready for " + candidateName, evaluationId));
        } else {
            notificationService.publish(organizationId, new NotificationEvent(
                    "questions-failed", "error",
                    "Could not generate interview questions for " + candidateName, evaluationId));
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