package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.JobProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JobProfileRepository extends JpaRepository<JobProfile, Long> {

    Optional<JobProfile> findOneById(Long id);
}