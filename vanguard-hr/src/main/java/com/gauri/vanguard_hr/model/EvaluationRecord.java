package com.gauri.vanguard_hr.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.TenantId;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Data
public class EvaluationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    private Candidate candidate;

    @ManyToOne
    private JobProfile jobProfile;

    private Double matchScore;
    private Double textSimilarity;

private Double skillCoverage;

    @ElementCollection
    private List<String> matchedSkills;

    @ElementCollection
    private List<String> missingSkills;

    @ElementCollection
    private List<String> generatedQuestions;

    @Column(columnDefinition = "TEXT")
    private String skillGapSummary;

    @Enumerated(EnumType.STRING)
    private EvaluationStatus status = EvaluationStatus.APPLIED;

    @Enumerated(EnumType.STRING)
private QuestionsStatus questionsStatus = QuestionsStatus.PENDING;

    @Column(columnDefinition = "TEXT")
    private String recruiterNotes;

    @TenantId
@Column(name = "organization_id", nullable = false, updatable = false)
private Long organizationId;

    private LocalDateTime createdAt = LocalDateTime.now();
    @Enumerated(EnumType.STRING)
private InsightsStatus insightsStatus = InsightsStatus.NONE;

@Column(columnDefinition = "TEXT")
private String insightSummary;

@Column(columnDefinition = "TEXT")
private String insightStandout;

// One item per line.
@Column(columnDefinition = "TEXT")
private String insightStrengths;

@Column(columnDefinition = "TEXT")
private String insightRisks;
}