package com.gauri.vanguard_hr.config;

import com.gauri.vanguard_hr.model.ActivityEntry;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.Organization;
import com.gauri.vanguard_hr.repository.ActivityEntryRepository;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.repository.OrganizationRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Spreads the freshly seeded demo evaluations over the past two months, so charts that depend on time
 * show realistic numbers. It only touches evaluations created in the last ten minutes, never real work.
 */
@Profile("!prod")
@Configuration
public class HistorySeeder {

    private static final Logger log = LoggerFactory.getLogger(HistorySeeder.class);

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    public CommandLineRunner backdateDemoHistory(OrganizationRepository organizationRepository,
                                                 EvaluationRecordRepository evaluationRepository,
                                                 ActivityEntryRepository activityRepository) {
        return args -> {
            Random random = new Random(7);
            for (Organization organization : organizationRepository.findAll()) {
                TenantContext.runAs(organization.getId(),
                        () -> backdate(evaluationRepository, activityRepository, random));
            }
        };
    }

    private void backdate(EvaluationRecordRepository evaluations, ActivityEntryRepository activity, Random random) {
        LocalDateTime freshSince = LocalDateTime.now().minusMinutes(10);
        Map<Long, List<ActivityEntry>> entriesByEvaluation = activity.findAll().stream()
                .collect(Collectors.groupingBy(ActivityEntry::getEvaluationId));

        int changed = 0;
        for (EvaluationRecord evaluation : evaluations.findAll()) {
            if (evaluation.getCreatedAt().isBefore(freshSince)) {
                continue;
            }
            List<ActivityEntry> entries = entriesByEvaluation.getOrDefault(evaluation.getId(), List.of()).stream()
                    .sorted(Comparator.comparing(ActivityEntry::getId))
                    .toList();

            int gapDays = entries.size() > 1 ? 8 + random.nextInt(35) : 0;
            LocalDateTime start = LocalDateTime.now()
                    .minusDays(gapDays + 2L + random.nextInt(25))
                    .minusHours(random.nextInt(20));

            evaluation.setCreatedAt(start);
            for (int i = 0; i < entries.size(); i++) {
                entries.get(i).setCreatedAt(i == 0 ? start : start.plusDays(gapDays).plusMinutes(i));
            }
            activity.saveAll(entries);
            evaluations.save(evaluation);
            changed++;
        }
        log.info("Backdated {} demo evaluations", changed);
    }
}