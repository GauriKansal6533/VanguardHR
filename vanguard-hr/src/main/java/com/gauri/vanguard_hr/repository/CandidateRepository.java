package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.Candidate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {

    /** A query, so the tenant filter is always applied. Use this instead of findById. */
    Optional<Candidate> findOneById(Long id);

    Optional<Candidate> findFirstByEmailIgnoreCase(String email);
}