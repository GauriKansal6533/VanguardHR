package com.gauri.vanguard_hr.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.TenantId;

import java.time.LocalDateTime;

@Entity
@Data
public class ResumeSecurityAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "organization_id", nullable = false, updatable = false)
    private Long organizationId;

    @Column(nullable = false, length = 100)
    private String ruleId;

    @Column(nullable = false)
    private LocalDateTime detectedAt = LocalDateTime.now();

    @Column(columnDefinition = "TEXT")
    private String matchedSnippet;

    @Column(nullable = false, length = 50)
    private String source;

    @Column(nullable = false, length = 30)
    private String outcome = "FLAGGED";
}
