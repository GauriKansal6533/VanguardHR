package com.gauri.vanguard_hr.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.TenantId;

import java.time.LocalDateTime;

@Entity
@Data
public class EmailMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "organization_id", nullable = false, updatable = false)
    private Long organizationId;

    /** The candidate this email belongs to, or null if the sender was not recognized. */
    private Long candidateId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EmailDirection direction;

    @Column(nullable = false)
    private String fromAddress;

    private String toAddress;

    @Column(nullable = false)
    private String subject;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String body;

    private LocalDateTime receivedAt = LocalDateTime.now();
}