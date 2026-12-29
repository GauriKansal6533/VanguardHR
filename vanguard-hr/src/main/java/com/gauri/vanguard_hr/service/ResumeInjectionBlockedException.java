package com.gauri.vanguard_hr.service;

public class ResumeInjectionBlockedException extends RuntimeException {

    public ResumeInjectionBlockedException() {
        super("Security check failed: suspicious instructions were detected in the resume.");
    }
}
