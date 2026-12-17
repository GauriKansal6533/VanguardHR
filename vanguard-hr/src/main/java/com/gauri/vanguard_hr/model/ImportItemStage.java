package com.gauri.vanguard_hr.model;

public enum ImportItemStage {
    QUEUED,
    PARSING,
    VECTORIZING,
    AI_QUESTIONS,
    DONE,
    FAILED,
    SKIPPED;

    public boolean isTerminal() {
        return this == DONE || this == FAILED || this == SKIPPED;
    }
}