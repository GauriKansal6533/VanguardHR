package com.gauri.vanguard_hr.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.TenantId;

import java.time.LocalDateTime;

@Entity
@Data
public class ImportItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "organization_id", nullable = false, updatable = false)
    private Long organizationId;

    @Column(nullable = false)
    private Long batchId;

    private String fileName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ImportItemStage stage = ImportItemStage.QUEUED;

    private String candidateName;

    private Long candidateId;

    private Long evaluationId;

    @Column(length = 500)
    private String message;

    private LocalDateTime updatedAt = LocalDateTime.now();
}