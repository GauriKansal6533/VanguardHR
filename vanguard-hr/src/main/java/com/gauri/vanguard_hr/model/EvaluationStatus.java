package com.gauri.vanguard_hr.model;

public enum EvaluationStatus {
    APPLIED("Applied"),
    SCREENING("Screening"),
    INTERVIEWING("Interviewing"),
    OFFERED("Offered"),
    HIRED("Hired"),
    REJECTED("Rejected");

    private final String label;

    EvaluationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}