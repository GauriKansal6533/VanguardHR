package com.gauri.vanguard_hr.controller;
import com.gauri.vanguard_hr.service.ResumeInjectionDetector;
import com.gauri.vanguard_hr.service.ResumeSecurityAuditService;
import com.gauri.vanguard_hr.service.ResumeInjectionBlockedException;
import com.gauri.vanguard_hr.dto.CandidateDTO;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.Candidate;
import com.gauri.vanguard_hr.repository.CandidateRepository;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.service.BlindMasking;
import com.gauri.vanguard_hr.service.ResumeTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/candidates")
public class CandidateController {

    @Autowired private CandidateRepository candidateRepository;
    @Autowired private EvaluationRecordRepository evaluationRecordRepository;
    @Autowired private ResumeTextExtractor resumeTextExtractor;
    @Autowired private BlindMasking blindMasking;
    @Autowired private ResumeInjectionDetector injectionDetector;
    @Autowired private ResumeSecurityAuditService auditService;

    @GetMapping
    public List<CandidateDTO> getAllCandidates() {
        return candidateRepository.findAll().stream().map(this::toDTO).toList();
    }

    @GetMapping("/{id}")
    public CandidateDTO getCandidate(@PathVariable Long id) {
        return toDTO(findOrThrow(id));
    }

    @PostMapping
public CandidateDTO createCandidate(@RequestBody CandidateDTO dto) {
    blindMasking.requireNotBlind("add candidates");
    validateResumeSecurity(dto.getResumeText());

    Candidate candidate = new Candidate();
    apply(candidate, dto);
    return toDTO(candidateRepository.save(candidate));
}

   @PutMapping("/{id}")
public CandidateDTO updateCandidate(@PathVariable Long id, @RequestBody CandidateDTO dto) {
    blindMasking.requireNotBlind("edit candidates");
    validateResumeSecurity(dto.getResumeText());

    Candidate candidate = findOrThrow(id);
    apply(candidate, dto);
    return toDTO(candidateRepository.save(candidate));
}

    @DeleteMapping("/{id}")
    public void deleteCandidate(@PathVariable Long id) {
        blindMasking.requireNotBlind("delete candidates");
        Candidate candidate = findOrThrow(id);
        evaluationRecordRepository.deleteByCandidateId(candidate.getId());
        candidateRepository.delete(candidate);
    }

    @PostMapping("/extract-text")
    public ResponseEntity<Map<String, String>> extractResumeText(@RequestParam("file") MultipartFile file) {
        try {
            return ResponseEntity.ok(Map.of("text", resumeTextExtractor.extractText(file)));
        } catch (ResumeTextExtractor.ResumeExtractionException e) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of("error", e.getMessage()));
        }
    }
    private void validateResumeSecurity(String resumeText) {
    List<ResumeInjectionDetector.Finding> findings =
            injectionDetector.inspect(resumeText);

    if (!findings.isEmpty()) {
        auditService.recordFindings(findings, "MANUAL_CANDIDATE_SUBMISSION");
        throw new ResumeInjectionBlockedException();
    }
}

    private Candidate findOrThrow(Long id) {
        return candidateRepository.findOneById(id)
                .orElseThrow(() -> new NotFoundException("Candidate not found."));
    }

    private void apply(Candidate candidate, CandidateDTO dto) {
        candidate.setName(dto.getName());
        candidate.setResumeText(dto.getResumeText());
        candidate.setEmail(dto.getEmail());
    }

    private CandidateDTO toDTO(Candidate candidate) {
        CandidateDTO dto = new CandidateDTO();
        dto.setId(candidate.getId());
        dto.setName(blindMasking.name(candidate.getId(), candidate.getName()));
        dto.setEmail(blindMasking.email(candidate.getEmail()));
        dto.setResumeText(blindMasking.text(candidate.getResumeText(), candidate.getName()));
        return dto;
    }
}