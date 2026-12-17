package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
}