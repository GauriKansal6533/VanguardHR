package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.dto.JobProfileDTO;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.JobProfile;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.repository.JobProfileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/job-profiles")
public class JobProfileController {

    @Autowired private JobProfileRepository jobProfileRepository;
    @Autowired private EvaluationRecordRepository evaluationRecordRepository;

    @GetMapping
    public List<JobProfileDTO> getAllJobProfiles() {
        return jobProfileRepository.findAll().stream().map(this::toDTO).toList();
    }

    @GetMapping("/{id}")
    public JobProfileDTO getJobProfile(@PathVariable Long id) {
        return toDTO(findOrThrow(id));
    }

    @PostMapping
    public JobProfileDTO createJobProfile(@RequestBody JobProfileDTO dto) {
        JobProfile jobProfile = new JobProfile();
        apply(jobProfile, dto);
        return toDTO(jobProfileRepository.save(jobProfile));
    }

    @PutMapping("/{id}")
    public JobProfileDTO updateJobProfile(@PathVariable Long id, @RequestBody JobProfileDTO dto) {
        JobProfile jobProfile = findOrThrow(id);
        apply(jobProfile, dto);
        return toDTO(jobProfileRepository.save(jobProfile));
    }

    @DeleteMapping("/{id}")
    public void deleteJobProfile(@PathVariable Long id) {
        JobProfile jobProfile = findOrThrow(id);
        evaluationRecordRepository.deleteByJobProfileId(jobProfile.getId());
        jobProfileRepository.delete(jobProfile);
    }

    private JobProfile findOrThrow(Long id) {
        return jobProfileRepository.findOneById(id)
                .orElseThrow(() -> new NotFoundException("Job profile not found."));
    }

    private void apply(JobProfile jobProfile, JobProfileDTO dto) {
        jobProfile.setTitle(dto.getTitle());
        jobProfile.setDescription(dto.getDescription());
        jobProfile.setRequiredSkills(dto.getRequiredSkills());
    }

    private JobProfileDTO toDTO(JobProfile jobProfile) {
        JobProfileDTO dto = new JobProfileDTO();
        dto.setId(jobProfile.getId());
        dto.setTitle(jobProfile.getTitle());
        dto.setDescription(jobProfile.getDescription());
        dto.setRequiredSkills(jobProfile.getRequiredSkills());
        return dto;
    }
}