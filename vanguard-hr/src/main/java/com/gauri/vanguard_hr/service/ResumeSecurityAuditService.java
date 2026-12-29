package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.model.ResumeSecurityAudit;
import com.gauri.vanguard_hr.repository.ResumeSecurityAuditRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ResumeSecurityAuditService {

    private final ResumeSecurityAuditRepository repository;

    public ResumeSecurityAuditService(ResumeSecurityAuditRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void recordFindings(
            List<ResumeInjectionDetector.Finding> findings,
            String source) {

        if (findings == null || findings.isEmpty()) {
            return;
        }

        // Require an authenticated tenant before writing a security event.
        TenantContext.require();

        for (ResumeInjectionDetector.Finding finding : findings) {
            ResumeSecurityAudit audit = new ResumeSecurityAudit();
            audit.setRuleId(finding.ruleId());
            audit.setMatchedSnippet(finding.matchedSnippet());
            audit.setSource(source);
            audit.setOutcome("FLAGGED");
            audit.setDetectedAt(LocalDateTime.now());

            repository.save(audit);
        }
    }
}
