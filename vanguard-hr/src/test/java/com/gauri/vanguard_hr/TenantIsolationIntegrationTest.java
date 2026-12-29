
package com.gauri.vanguard_hr;

import com.gauri.vanguard_hr.model.Candidate;
import com.gauri.vanguard_hr.model.Organization;
import com.gauri.vanguard_hr.repository.CandidateRepository;
import com.gauri.vanguard_hr.repository.OrganizationRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Profile;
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
class TenantIsolationIntegrationTest {

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Test
    void organizationsCannotAccessEachOthersCandidates() {

        Organization organizationA = createOrganization("Tenant Test A");
        Organization organizationB = createOrganization("Tenant Test B");

        Candidate candidateA = createCandidate(
                organizationA.getId(),
                "Candidate A",
                "tenant-a-test@example.com"
        );

        Candidate candidateB = createCandidate(
                organizationB.getId(),
                "Candidate B",
                "tenant-b-test@example.com"
        );

        // Organization A can access its own candidate.
        assertTrue(asTenant(organizationA.getId(),
                () -> candidateRepository.findOneById(candidateA.getId()).isPresent()));

        // Organization B can access its own candidate.
        assertTrue(asTenant(organizationB.getId(),
                () -> candidateRepository.findOneById(candidateB.getId()).isPresent()));

        // Organization A cannot access Organization B's candidate.
        assertTrue(asTenant(organizationA.getId(),
                () -> candidateRepository.findOneById(candidateB.getId()).isEmpty()));

        // Organization B cannot access Organization A's candidate.
        assertTrue(asTenant(organizationB.getId(),
                () -> candidateRepository.findOneById(candidateA.getId()).isEmpty()));

        // Email searches must also respect tenant boundaries.
        assertTrue(asTenant(organizationA.getId(),
                () -> candidateRepository.findFirstByEmailIgnoreCase(
                        "tenant-b-test@example.com").isEmpty()));

        // No tenant context must expose neither candidate.
        List<Candidate> withoutTenant = transactionTemplate.execute(
                status -> candidateRepository.findAll()
        );

        assertNotNull(withoutTenant);
        assertTrue(withoutTenant.isEmpty(),
                "A query without tenant context must not expose candidates.");

        TenantContext.clear();
    }

    private Organization createOrganization(String name) {
        return transactionTemplate.execute(status -> {
            Organization organization = new Organization();
            organization.setName(name);
            return organizationRepository.save(organization);
        });
    }

    private Candidate createCandidate(
            Long organizationId,
            String name,
            String email) {

        return asTenant(organizationId, () ->
                candidateRepository.save(candidate(name, email))
        );
    }

    private Candidate candidate(String name, String email) {
        Candidate candidate = new Candidate();
        candidate.setName(name);
        candidate.setEmail(email);
        candidate.setResumeText("Integration test resume.");
        return candidate;
    }

    private <T> T asTenant(Long organizationId, Supplier<T> action) {
        return TenantContext.callAs(
                organizationId,
                () -> transactionTemplate.execute(status -> action.get())
        );
    }
}
