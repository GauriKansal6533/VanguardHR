package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.dto.MeDTO;
import com.gauri.vanguard_hr.exception.BadRequestException;
import com.gauri.vanguard_hr.exception.UnauthorizedException;
import com.gauri.vanguard_hr.model.Recruiter;
import com.gauri.vanguard_hr.repository.RecruiterRepository;
import com.gauri.vanguard_hr.service.BlindModeService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final RecruiterRepository recruiterRepository;
    private final BlindModeService blindModeService;

    public MeController(RecruiterRepository recruiterRepository, BlindModeService blindModeService) {
        this.recruiterRepository = recruiterRepository;
        this.blindModeService = blindModeService;
    }

    @GetMapping
    public MeDTO me() {
        return build(currentUsername());
    }

    @PutMapping("/blind-mode")
    public MeDTO setBlindMode(@RequestBody Map<String, Boolean> body) {
        Boolean enabled = body.get("enabled");
        if (enabled == null) {
            throw new BadRequestException("Say whether blind mode should be on or off.");
        }
        String username = currentUsername();
        blindModeService.set(username, enabled);
        return build(username);
    }

    private MeDTO build(String username) {
        Recruiter recruiter = recruiterRepository.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException("Sign in again."));
        return new MeDTO(recruiter.getFullName(), recruiter.getOrganization().getName(),
                blindModeService.isBlind(username));
    }

    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new UnauthorizedException("Sign in again.");
        }
        return authentication.getName();
    }
}