package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.dto.EmailMessageDTO;
import com.gauri.vanguard_hr.model.Candidate;
import com.gauri.vanguard_hr.model.EmailMessage;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.repository.CandidateRepository;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.service.BlindMasking;
import com.gauri.vanguard_hr.service.InboxService;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
public class InboxController {

    private static final String HIDDEN = "Hidden in blind mode";

    private final InboxService inboxService;
    private final CandidateRepository candidateRepository;
    private final EvaluationRecordRepository evaluationRecordRepository;
    private final BlindMasking blindMasking;

    public InboxController(InboxService inboxService,
                           CandidateRepository candidateRepository,
                           EvaluationRecordRepository evaluationRecordRepository,
                           BlindMasking blindMasking) {
        this.inboxService = inboxService;
        this.candidateRepository = candidateRepository;
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.blindMasking = blindMasking;
    }

    @GetMapping("/api/inbox")
    public List<EmailMessageDTO> inbox() {
        return toDtos(inboxService.recent());
    }

    @PostMapping("/api/inbox/simulate")
    public Map<String, Integer> simulate(@RequestParam(defaultValue = "next") String mode) {
        return Map.of("delivered", inboxService.simulate(mode));
    }

    @GetMapping("/api/candidates/{id}/emails")
    public List<EmailMessageDTO> thread(@PathVariable Long id) {
        return toDtos(inboxService.forCandidate(id));
    }

    @PostMapping("/api/candidates/{id}/emails")
    public EmailMessageDTO send(@PathVariable Long id, @RequestBody Map<String, String> body) {
        EmailMessage email = inboxService.logOutbound(id, body.get("subject"), body.get("body"));
        return toDtos(List.of(email)).get(0);
    }

    private List<EmailMessageDTO> toDtos(List<EmailMessage> emails) {
        Map<Long, Candidate> candidates = candidateRepository.findAll().stream()
                .collect(Collectors.toMap(Candidate::getId, Function.identity()));

        // The most recent evaluation of each candidate, so the inbox can link to their page.
        Map<Long, Long> latestEvaluation = new HashMap<>();
        for (EvaluationRecord evaluation : evaluationRecordRepository.findAll()) {
            latestEvaluation.merge(evaluation.getCandidate().getId(), evaluation.getId(), Math::max);
        }

        return emails.stream().map(email -> {
            Candidate candidate = email.getCandidateId() == null ? null : candidates.get(email.getCandidateId());
            String realName = candidate == null ? null : candidate.getName();
            boolean blind = blindMasking.active();
            return new EmailMessageDTO(
                    email.getId(),
                    email.getDirection().name(),
                    blind ? HIDDEN : email.getFromAddress(),
                    blind ? HIDDEN : email.getToAddress(),
                    blindMasking.text(email.getSubject(), realName),
                    blindMasking.text(email.getBody(), realName),
                    email.getReceivedAt(),
                    candidate != null,
                    email.getCandidateId(),
                    candidate == null ? null : blindMasking.name(candidate.getId(), realName),
                    email.getCandidateId() == null ? null : latestEvaluation.get(email.getCandidateId()));
        }).toList();
    }
}