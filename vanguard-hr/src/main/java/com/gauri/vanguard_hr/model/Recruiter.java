package com.gauri.vanguard_hr.model;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class Recruiter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    private String passwordHash;
    private boolean blindMode = false;

    private String fullName;

    @ManyToOne(optional = false)
    private Organization organization;
}