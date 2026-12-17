package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.model.ActivityEntry;
import com.gauri.vanguard_hr.model.ActivityType;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.repository.ActivityEntryRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ActivityService {

    private final ActivityEntryRepository repository;

    public ActivityService(ActivityEntryRepository repository) {
        this.repository = repository;
    }

    public void record(EvaluationRecord evaluation, ActivityType type, String detail) {
        ActivityEntry entry = new ActivityEntry();
        entry.setEvaluationId(evaluation.getId());
        entry.setCandidateId(evaluation.getCandidate().getId());
        entry.setEventType(type);
        entry.setCandidateName(evaluation.getCandidate().getName());
        entry.setJobProfileTitle(evaluation.getJobProfile().getTitle());
        entry.setDetail(detail);
        entry.setActor(currentActor());
        repository.save(entry);
    }

    public List<ActivityEntry> forEvaluation(Long evaluationId) {
        return repository.findByEvaluationIdOrderByCreatedAtDescIdDesc(evaluationId);
    }

    public List<ActivityEntry> recent(int limit) {
        int size = Math.min(Math.max(limit, 1), 50);
        return repository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, size));
    }

    /** The signed in user, or "system" for work done outside a request, such as the demo data seeder. */
    private String currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return "system";
        }
        return authentication.getName();
    }
}