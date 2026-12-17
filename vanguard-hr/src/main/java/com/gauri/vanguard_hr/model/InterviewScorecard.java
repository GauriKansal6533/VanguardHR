package com.gauri.vanguard_hr.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.TenantId;

import java.time.LocalDateTime;

@Entity
@Data
public class InterviewScorecard {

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
    private ScorecardStatus status = ScorecardStatus.PENDING;

    private Integer overallRating;
    private Integer communication;
    private Integer technicalDepth;

    // One item per line.
    @Column(columnDefinition = "TEXT")
    private String strengths;

    @Column(columnDefinition = "TEXT")
    private String concerns;

    private String recommendation;

    @Column(columnDefinition = "TEXT")
    private String summary;

    private int answerCount;

    private int durationSeconds;

    private String createdBy;

    private LocalDateTime createdAt = LocalDateTime.now();
}