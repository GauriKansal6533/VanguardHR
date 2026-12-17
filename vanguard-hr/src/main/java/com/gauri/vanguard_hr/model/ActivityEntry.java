package com.gauri.vanguard_hr.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.TenantId;

import java.time.LocalDateTime;

@Entity
@Data
public class ActivityEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "organization_id", nullable = false, updatable = false)
    private Long organizationId;

    @Column(nullable = false)
    private Long evaluationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ActivityType eventType;

    // Names are copied in, so the log still reads correctly after a candidate is deleted.
    private String candidateName;

    private String jobProfileTitle;

    @Column(columnDefinition = "TEXT")
    private String detail;

    private String actor;
    private Long candidateId;

    private LocalDateTime createdAt = LocalDateTime.now();
}