package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.ResumeSecurityAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ResumeSecurityAuditRepository
        extends JpaRepository<ResumeSecurityAudit, Long> {

    List<ResumeSecurityAudit> findByRuleIdOrderByDetectedAtDesc(String ruleId);
}
