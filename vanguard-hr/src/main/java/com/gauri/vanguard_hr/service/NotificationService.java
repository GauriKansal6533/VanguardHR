package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.NotificationEvent;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Keeps the open notification streams, grouped by organization, so an event only reaches its own organization. */
@Service
public class NotificationService {

    private static final long TIMEOUT_MS = 30 * 60 * 1000L;

    private record Subscriber(String username, SseEmitter emitter) {
    }

    private record CandidateRef(Long id, String name) {
    }

    private final Map<Long, List<Subscriber>> subscribersByOrganization = new ConcurrentHashMap<>();
    private final BlindModeService blindModeService;
    private final BlindMasking blindMasking;
    private final EvaluationRecordRepository evaluationRecordRepository;
    private final TransactionTemplate transactionTemplate;

    public NotificationService(BlindModeService blindModeService,
                               BlindMasking blindMasking,
                               EvaluationRecordRepository evaluationRecordRepository,
                               PlatformTransactionManager transactionManager) {
        this.blindModeService = blindModeService;
        this.blindMasking = blindMasking;
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public SseEmitter subscribe(Long organizationId, String username) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        Subscriber subscriber = new Subscriber(username, emitter);
        List<Subscriber> subscribers =
                subscribersByOrganization.computeIfAbsent(organizationId, id -> new CopyOnWriteArrayList<>());
        subscribers.add(subscriber);

        Runnable cleanup = () -> subscribers.remove(subscriber);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());

        try {
            emitter.send(SseEmitter.event().name("connected").data("ok"));
        } catch (IOException | IllegalStateException e) {
            cleanup.run();
        }
        return emitter;
    }

    public void publish(Long organizationId, NotificationEvent event) {
        List<Subscriber> subscribers = subscribersByOrganization.get(organizationId);
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }

        boolean lookedUp = false;
        CandidateRef candidate = null;

        for (Subscriber subscriber : subscribers) {
            NotificationEvent toSend = event;
            if (event.evaluationId() != null && blindModeService.isBlind(subscriber.username())) {
                if (!lookedUp) {
                    candidate = findCandidate(event.evaluationId());
                    lookedUp = true;
                }
                toSend = blindVersion(event, candidate);
            }
            try {
                subscriber.emitter().send(
                        SseEmitter.event().name("notification").data(toSend, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException e) {
                subscribers.remove(subscriber);
            }
        }
    }

    /** A blind user never sees the real name. If the candidate cannot be found, the message is made generic. */
    private NotificationEvent blindVersion(NotificationEvent event, CandidateRef candidate) {
        String message = candidate == null || candidate.name() == null
                ? "A background task finished."
                : event.message().replace(candidate.name(), blindMasking.label(candidate.id()));
        return new NotificationEvent(event.type(), event.level(), message, event.evaluationId());
    }

    private CandidateRef findCandidate(Long evaluationId) {
        return transactionTemplate.execute(status -> evaluationRecordRepository.findOneById(evaluationId)
                .map(record -> new CandidateRef(record.getCandidate().getId(), record.getCandidate().getName()))
                .orElse(null));
    }

    /** A comment line every 25 seconds stops idle connections from being dropped. */
    @Scheduled(fixedDelay = 25_000)
    public void heartbeat() {
        subscribersByOrganization.values().forEach(subscribers -> {
            for (Subscriber subscriber : subscribers) {
                try {
                    subscriber.emitter().send(SseEmitter.event().comment("keepalive"));
                } catch (IOException | IllegalStateException e) {
                    subscribers.remove(subscriber);
                }
            }
        });
    }
}