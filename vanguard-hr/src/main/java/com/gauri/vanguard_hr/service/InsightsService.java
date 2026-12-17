package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.exception.ConflictException;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.InsightsStatus;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;

@Service
public class InsightsService {

    private static final Logger log = LoggerFactory.getLogger(InsightsService.class);

    private final EvaluationRecordRepository evaluationRecordRepository;
    private final InsightsJobService insightsJobService;

    public InsightsService(EvaluationRecordRepository evaluationRecordRepository,
                           InsightsJobService insightsJobService) {
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.insightsJobService = insightsJobService;
    }

    /** Marks the insights as being written and starts the background job. Can be used again to refresh them. */
    public EvaluationRecord request(Long evaluationId) {
        EvaluationRecord record = evaluationRecordRepository.findOneById(evaluationId)
                .orElseThrow(() -> new NotFoundException("Evaluation not found."));
        if (record.getInsightsStatus() == InsightsStatus.PENDING) {
            throw new ConflictException("Insights are already being written for this candidate.");
        }

        record.setInsightsStatus(InsightsStatus.PENDING);
        EvaluationRecord saved = evaluationRecordRepository.save(record);

        try {
            insightsJobService.generate(saved.getId());
        } catch (TaskRejectedException e) {
            log.warn("The AI queue is full. Marking insights for evaluation {} as failed.", saved.getId());
            saved.setInsightsStatus(InsightsStatus.FAILED);
            saved = evaluationRecordRepository.save(saved);
        }
        return saved;
    }
}