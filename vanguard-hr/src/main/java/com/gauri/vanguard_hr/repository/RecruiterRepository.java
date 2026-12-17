package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.Recruiter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RecruiterRepository extends JpaRepository<Recruiter, Long> {

    Optional<Recruiter> findByUsername(String username);
}