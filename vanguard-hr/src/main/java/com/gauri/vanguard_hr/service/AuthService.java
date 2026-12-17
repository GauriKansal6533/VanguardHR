package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.AuthResponse;
import com.gauri.vanguard_hr.dto.LoginRequest;
import com.gauri.vanguard_hr.dto.SignupRequest;
import com.gauri.vanguard_hr.exception.ConflictException;
import com.gauri.vanguard_hr.exception.UnauthorizedException;
import com.gauri.vanguard_hr.model.Organization;
import com.gauri.vanguard_hr.model.Recruiter;
import com.gauri.vanguard_hr.repository.OrganizationRepository;
import com.gauri.vanguard_hr.repository.RecruiterRepository;
import com.gauri.vanguard_hr.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final String BAD_CREDENTIALS = "Invalid username or password.";

    private final RecruiterRepository recruiterRepository;
    private final OrganizationRepository organizationRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(RecruiterRepository recruiterRepository,
                       OrganizationRepository organizationRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil) {
        this.recruiterRepository = recruiterRepository;
        this.organizationRepository = organizationRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public AuthResponse login(LoginRequest request) {
        Recruiter recruiter = recruiterRepository.findByUsername(normalize(request.username()))
                .orElseThrow(() -> new UnauthorizedException(BAD_CREDENTIALS));

        // The same message for an unknown user and a wrong password, so accounts cannot be probed.
        if (!passwordEncoder.matches(request.password(), recruiter.getPasswordHash())) {
            throw new UnauthorizedException(BAD_CREDENTIALS);
        }
        return toResponse(recruiter);
    }

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        String username = normalize(request.email());
        if (recruiterRepository.findByUsername(username).isPresent()) {
            throw new ConflictException("An account with this email already exists.");
        }

        Organization organization = new Organization();
        organization.setName(request.organizationName().trim());
        organization = organizationRepository.save(organization);

        Recruiter recruiter = new Recruiter();
        recruiter.setUsername(username);
        recruiter.setPasswordHash(passwordEncoder.encode(request.password()));
        recruiter.setFullName(request.fullName().trim());
        recruiter.setOrganization(organization);
        recruiterRepository.save(recruiter);

        return toResponse(recruiter);
    }

    private String normalize(String value) {
        return value.trim().toLowerCase();
    }

    private AuthResponse toResponse(Recruiter recruiter) {
        String token = jwtUtil.generateToken(recruiter.getUsername(), recruiter.getOrganization().getId());
        return new AuthResponse(token, recruiter.getFullName(), recruiter.getOrganization().getName());
    }
}