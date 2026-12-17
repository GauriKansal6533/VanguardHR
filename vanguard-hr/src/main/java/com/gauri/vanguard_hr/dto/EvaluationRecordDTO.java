package com.gauri.vanguard_hr.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class EvaluationRecordDTO {

    private Long id;

    private Long candidateId;
    private String candidateName;
    private String insightsStatus;
private String insightSummary;
private String insightStandout;
private List<String> insightStrengths;
private List<String> insightRisks;

    private Long jobProfileId;
    private String jobProfileTitle;

    private Double matchScore;
    private Double textSimilarity;
private Double skillCoverage;
private Double textWeight;
private Double skillWeight;
private String questionsStatus;

    private List<String> matchedSkills;
    private List<String> missingSkills;

    private List<String> generatedQuestions;

    private String skillGapSummary;

    private String status;

    private String recruiterNotes;

    private LocalDateTime createdAt;
}