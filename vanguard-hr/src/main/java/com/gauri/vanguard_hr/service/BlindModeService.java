package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.Recruiter;
import com.gauri.vanguard_hr.repository.RecruiterRepository;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BlindModeService {

    private final RecruiterRepository recruiterRepository;
    private final Map<String, Boolean> cache = new ConcurrentHashMap<>();

    public BlindModeService(RecruiterRepository recruiterRepository) {
        this.recruiterRepository = recruiterRepository;
    }

    public boolean isBlind(String username) {
        if (username == null) {
            return false;
        }
        return cache.computeIfAbsent(username,
                name -> recruiterRepository.findByUsername(name).map(Recruiter::isBlindMode).orElse(false));
    }

    public void set(String username, boolean enabled) {
        Recruiter recruiter = recruiterRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("Account not found."));
        recruiter.setBlindMode(enabled);
        recruiterRepository.save(recruiter);
        cache.put(username, enabled);
    }
}