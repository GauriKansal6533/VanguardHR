package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.exception.ConflictException;
import com.gauri.vanguard_hr.security.BlindModeContext;
import org.springframework.stereotype.Component;

@Component
public class BlindMasking {

    private final ResumeRedactor redactor;

    public BlindMasking(ResumeRedactor redactor) {
        this.redactor = redactor;
    }

    public boolean active() {
        return BlindModeContext.isBlind();
    }

    public String label(Long candidateId) {
        return candidateId == null ? "Candidate" : String.format("Candidate #%03d", candidateId);
    }

    public String name(Long candidateId, String realName) {
        return active() ? label(candidateId) : realName;
    }

    public String email(String email) {
        return active() && email != null ? "Hidden in blind mode" : email;
    }

    public String text(String text, String candidateName) {
        return active() ? redactor.redact(text, candidateName) : text;
    }

    /** Stops changes to candidate records while blind mode is on, so masked values are never saved. */
    public void requireNotBlind(String action) {
        if (active()) {
            throw new ConflictException("Blind mode is on. Turn it off to " + action + ".");
        }
    }
}