
package com.gauri.vanguard_hr;

import com.gauri.vanguard_hr.model.*;
import com.gauri.vanguard_hr.repository.*;
import com.gauri.vanguard_hr.tenant.TenantContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@ActiveProfiles("prod")
class EvaluationTenantIsolationIntegrationTest {

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private JobProfileRepository jobProfileRepository;

    @Autowired
    private EvaluationRecordRepository evaluationRecordRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        TenantContext.clear();
        transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @AfterEach
    void cleanUp() {
        TenantContext.clear();
    }

    @Test
    void organizationsCannotAccessEachOthersEvaluationsOrCollections() {

        Organization organizationA = createOrganization("Evaluation Tenant A");
        Organization organizationB = createOrganization("Evaluation Tenant B");

        EvaluationRecord evaluationA = createEvaluation(
                organizationA.getId(), "Candidate A", "Java Developer A");

        EvaluationRecord evaluationB = createEvaluation(
                organizationB.getId(), "Candidate B", "Java Developer B");


// Tenant A can access its own evaluation and collections.
asTenant(organizationA.getId(), () -> {
    EvaluationRecord ownA = evaluationRecordRepository
            .findOneById(evaluationA.getId())
            .orElseThrow();

    assertEquals(List.of("Java", "Spring Boot"), ownA.getMatchedSkills());
    assertEquals(List.of("Docker"), ownA.getMissingSkills());
    assertEquals(List.of("Explain Java"), ownA.getGeneratedQuestions());

    return null;
});

// Tenant B can access its own evaluation and collections.
asTenant(organizationB.getId(), () -> {
    EvaluationRecord ownB = evaluationRecordRepository
            .findOneById(evaluationB.getId())
            .orElseThrow();

    assertEquals(List.of("Python", "Django"), ownB.getMatchedSkills());
    assertEquals(List.of("Kubernetes"), ownB.getMissingSkills());
    assertEquals(List.of("Explain Python"), ownB.getGeneratedQuestions());

    return null;
});



        // Cross-tenant evaluation lookup must fail.
        assertTrue(asTenant(
                organizationA.getId(),
                () -> evaluationRecordRepository.findOneById(evaluationB.getId()).isEmpty()
        ));

        assertTrue(asTenant(
                organizationB.getId(),
                () -> evaluationRecordRepository.findOneById(evaluationA.getId()).isEmpty()
        ));

        // Derived existence queries must also respect tenant isolation.
        assertFalse(asTenant(
                organizationA.getId(),
                () -> evaluationRecordRepository.existsByCandidateIdAndJobProfileId(
                        evaluationB.getCandidate().getId(),
                        evaluationB.getJobProfile().getId())
        ));

        assertFalse(asTenant(
                organizationB.getId(),
                () -> evaluationRecordRepository.existsByCandidateIdAndJobProfileId(
                        evaluationA.getCandidate().getId(),
                        evaluationA.getJobProfile().getId())
        ));

        // No tenant context must expose no evaluations.
        List<EvaluationRecord> withoutTenant = transactionTemplate.execute(
                status -> evaluationRecordRepository.findAll()
        );

        assertNotNull(withoutTenant);
        assertTrue(withoutTenant.isEmpty(),
                "Queries without tenant context must not expose evaluations.");
    }

    private Organization createOrganization(String name) {
        return transactionTemplate.execute(status -> {
            Organization organization = new Organization();
            organization.setName(name);
            return organizationRepository.save(organization);
        });
    }

    private EvaluationRecord createEvaluation(
            Long organizationId,
            String candidateName,
            String jobTitle) {

        return asTenant(organizationId, () -> {

            Candidate candidate = new Candidate();
            candidate.setName(candidateName);
            candidate.setEmail(candidateName.toLowerCase().replace(" ", ".")
                    + "@example.com");
            candidate.setResumeText("Integration test resume.");
            candidate = candidateRepository.save(candidate);

            JobProfile job = new JobProfile();
            job.setTitle(jobTitle);
            job.setDescription("Integration test job.");
            job.setRequiredSkills("Java, Spring Boot");
            job = jobProfileRepository.save(job);

            EvaluationRecord evaluation = new EvaluationRecord();
            evaluation.setCandidate(candidate);
            evaluation.setJobProfile(job);
            evaluation.setMatchScore(85.0);
            evaluation.setTextSimilarity(0.80);
            evaluation.setSkillCoverage(0.90);
            evaluation.setMatchedSkills(
                    organizationId.equals(1L)
                            ? List.of("Java", "Spring Boot")
                            : List.of("Python", "Django")
            );
            evaluation.setMissingSkills(
                    organizationId.equals(1L)
                            ? List.of("Docker")
                            : List.of("Kubernetes")
            );
            evaluation.setGeneratedQuestions(
                    organizationId.equals(1L)
                            ? List.of("Explain Java")
                            : List.of("Explain Python")
            );

            return evaluationRecordRepository.save(evaluation);
        });
    }

    private <T> T asTenant(Long organizationId, Supplier<T> action) {
        return TenantContext.callAs(
                organizationId,
                () -> transactionTemplate.execute(status -> action.get())
        );
    }
}
