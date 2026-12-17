package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.dto.ActivityDTO;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.ActivityEntry;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.service.ActivityService;
import com.gauri.vanguard_hr.service.BlindMasking;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ActivityController {

    private final ActivityService activityService;
    private final EvaluationRecordRepository evaluationRecordRepository;
    private final BlindMasking blindMasking;

    public ActivityController(ActivityService activityService,
                              EvaluationRecordRepository evaluationRecordRepository,
                              BlindMasking blindMasking) {
        this.activityService = activityService;
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.blindMasking = blindMasking;
    }

    @GetMapping("/api/activity")
    public List<ActivityDTO> recent(@RequestParam(defaultValue = "12") int limit) {
        return activityService.recent(limit).stream().map(this::toDto).toList();
    }

    @GetMapping("/api/evaluations/{id}/activity")
    public List<ActivityDTO> forEvaluation(@PathVariable Long id) {
        // The lookup is tenant filtered, so another organization's id gives a 404.
        evaluationRecordRepository.findOneById(id)
                .orElseThrow(() -> new NotFoundException("Evaluation not found."));
        return activityService.forEvaluation(id).stream().map(this::toDto).toList();
    }

    private ActivityDTO toDto(ActivityEntry entry) {
        return new ActivityDTO(
                entry.getId(),
                entry.getEvaluationId(),
                entry.getEventType().name(),
                blindMasking.name(entry.getCandidateId(), entry.getCandidateName()),
                entry.getJobProfileTitle(),
                entry.getDetail(),
                entry.getActor(),
                entry.getCreatedAt());
    }
}