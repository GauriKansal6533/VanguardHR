package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.NotificationEvent;
import com.gauri.vanguard_hr.exception.ApiException;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.Candidate;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.ImportBatch;
import com.gauri.vanguard_hr.model.ImportItem;
import com.gauri.vanguard_hr.model.ImportItemStage;
import com.gauri.vanguard_hr.repository.CandidateRepository;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.repository.ImportBatchRepository;
import com.gauri.vanguard_hr.repository.ImportItemRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ImportWorker {

    private static final Logger log = LoggerFactory.getLogger(ImportWorker.class);

    private final ImportItemRepository itemRepository;
    private final ImportBatchRepository batchRepository;
    private final CandidateRepository candidateRepository;
    private final EvaluationRecordRepository evaluationRecordRepository;
    private final ResumeTextExtractor textExtractor;
    private final ResumeFieldExtractor fieldExtractor;
    private final EvaluationService evaluationService;
    private final QuestionJobService questionJobService;
    private final NotificationService notificationService;

    private final Object candidateLock = new Object();
    private final Set<Long> notifiedBatches = ConcurrentHashMap.newKeySet();

    public ImportWorker(ImportItemRepository itemRepository,
                        ImportBatchRepository batchRepository,
                        CandidateRepository candidateRepository,
                        EvaluationRecordRepository evaluationRecordRepository,
                        ResumeTextExtractor textExtractor,
                        ResumeFieldExtractor fieldExtractor,
                        EvaluationService evaluationService,
                        QuestionJobService questionJobService,
                        NotificationService notificationService) {
        this.itemRepository = itemRepository;
        this.batchRepository = batchRepository;
        this.candidateRepository = candidateRepository;
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.textExtractor = textExtractor;
        this.fieldExtractor = fieldExtractor;
        this.evaluationService = evaluationService;
        this.questionJobService = questionJobService;
        this.notificationService = notificationService;
    }

    /** Takes one resume from parsing to finished, on the import- worker pool, as the organization that uploaded it. */
    @Async("importTaskExecutor")
    public void process(Long itemId, byte[] pdf, String fileName) {
        Long organizationId = TenantContext.get();
        ImportItem item = itemRepository.findOneById(itemId).orElse(null);
        if (item == null) {
            return;
        }

        try {
            ImportBatch batch = batchRepository.findOneById(item.getBatchId())
                    .orElseThrow(() -> new NotFoundException("Import not found."));

            item = update(item, ImportItemStage.PARSING, null);
            String text = textExtractor.extractText(pdf, fileName);

            Candidate candidate = findOrCreateCandidate(text, fileName);
            item.setCandidateId(candidate.getId());
            item.setCandidateName(candidate.getName());

            if (evaluationRecordRepository.existsByCandidateIdAndJobProfileId(
                    candidate.getId(), batch.getJobProfileId())) {
                update(item, ImportItemStage.SKIPPED, "Already evaluated for this role.");
                return;
            }

            item = update(item, ImportItemStage.VECTORIZING, null);
            EvaluationRecord record = evaluationService.createEvaluation(
                    candidate.getId(), batch.getJobProfileId(), null);
            item.setEvaluationId(record.getId());

            item = update(item, ImportItemStage.AI_QUESTIONS, null);
            boolean questionsWritten = questionJobService.run(
                    record.getId(), batch.getJobProfileTitle(), record.getSkillGapSummary(), false);

            update(item, ImportItemStage.DONE, questionsWritten
                    ? "Imported and scored."
                    : "Scored. The interview questions could not be written. Retry from the candidate.");

        } catch (ResumeTextExtractor.ResumeExtractionException | ApiException e) {
            update(item, ImportItemStage.FAILED, e.getMessage());
        } catch (Exception e) {
            log.error("Import of {} failed", fileName, e);
            update(item, ImportItemStage.FAILED, "Unexpected error while importing this file.");
        } finally {
            notifyIfFinished(item.getBatchId(), organizationId);
        }
    }

    /** One person is one candidate: a resume with an email that already exists reuses that candidate. */
    private Candidate findOrCreateCandidate(String text, String fileName) {
        String email = fieldExtractor.findEmail(text);
        synchronized (candidateLock) {
            if (email != null) {
                Optional<Candidate> existing = candidateRepository.findFirstByEmailIgnoreCase(email);
                if (existing.isPresent()) {
                    return existing.get();
                }
            }
            Candidate candidate = new Candidate();
            candidate.setName(fieldExtractor.guessName(text, fileName));
            candidate.setEmail(email);
            candidate.setResumeText(text);
            return candidateRepository.save(candidate);
        }
    }

    private ImportItem update(ImportItem item, ImportItemStage stage, String message) {
        item.setStage(stage);
        item.setMessage(message);
        item.setUpdatedAt(LocalDateTime.now());
        return itemRepository.save(item);
    }

    /** Sends one notification when the last file of a batch finishes. */
    private void notifyIfFinished(Long batchId, Long organizationId) {
        if (organizationId == null) {
            return;
        }
        List<ImportItem> items = itemRepository.findByBatchIdOrderByIdAsc(batchId);
        if (items.isEmpty() || !items.stream().allMatch(i -> i.getStage().isTerminal())) {
            return;
        }
        if (!notifiedBatches.add(batchId)) {
            return;
        }

        long imported = items.stream().filter(i -> i.getStage() == ImportItemStage.DONE).count();
        long skipped = items.stream().filter(i -> i.getStage() == ImportItemStage.SKIPPED).count();
        long failed = items.stream().filter(i -> i.getStage() == ImportItemStage.FAILED).count();

        notificationService.publish(organizationId, new NotificationEvent(
                "import-finished",
                imported > 0 ? "success" : "error",
                "Import finished: " + imported + " imported, " + skipped + " skipped, " + failed + " failed",
                null));
    }
}