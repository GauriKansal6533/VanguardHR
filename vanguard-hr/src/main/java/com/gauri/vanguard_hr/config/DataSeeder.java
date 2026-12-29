package com.gauri.vanguard_hr.config;

import com.gauri.vanguard_hr.model.Candidate;
import com.gauri.vanguard_hr.model.EvaluationRecord;
import com.gauri.vanguard_hr.model.EvaluationStatus;
import com.gauri.vanguard_hr.model.JobProfile;
import com.gauri.vanguard_hr.model.Organization;
import com.gauri.vanguard_hr.model.Recruiter;
import com.gauri.vanguard_hr.repository.CandidateRepository;
import com.gauri.vanguard_hr.repository.JobProfileRepository;
import com.gauri.vanguard_hr.repository.OrganizationRepository;
import com.gauri.vanguard_hr.repository.RecruiterRepository;
import com.gauri.vanguard_hr.service.EvaluationService;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.context.annotation.Profile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Demo data. All names and resumes are invented. The questions are ready made samples, so starting the
 * app is instant and uses none of the free AI quota. Evaluations created in the app still use Gemini.
 */
@Profile("!prod")
@Configuration
public class DataSeeder {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private record RoleSpec(
            String title,
            String description,
            List<String> requiredSkills,
            List<String> extraSkills,
            List<String> intros,
            List<String> questions) {
    }

    private static final RoleSpec BACKEND = new RoleSpec(
            "Java Backend Developer",
            "Build and maintain REST services in Java with Spring Boot. Design relational schemas, write SQL, and ship containerized services with Git based workflows.",
            List.of("Java", "Spring Boot", "SQL", "REST APIs", "Git", "Docker"),
            List.of("PostgreSQL", "Maven", "Kafka", "Redis", "JUnit", "Microservices"),
            List.of(
                    "Backend developer with %d years of experience building and maintaining server side applications.",
                    "Software engineer with %d years of experience designing services and data models for business applications.",
                    "Developer with %d years of experience shipping production services for customer facing products."),
            List.of(
                    "Explain how Spring Boot auto-configuration decides which beans to create, and how you would override one of them.",
                    "Walk through how you would design a REST endpoint to create an order, including validation, error responses, and idempotency.",
                    "How would you find and fix a slow SQL query that sits behind an API endpoint?"));

    private static final RoleSpec DATA = new RoleSpec(
            "Data Analyst",
            "Analyse business data, build reports and dashboards, and communicate findings. Work with SQL databases and Python for cleaning and visualisation.",
            List.of("SQL", "Python", "Excel", "Tableau", "Statistics"),
            List.of("Power BI", "Pandas", "A/B Testing", "Forecasting", "Data Cleaning"),
            List.of(
                    "Data analyst with %d years of experience turning raw data into reports for business teams.",
                    "Analyst with %d years of experience building dashboards and presenting findings to managers.",
                    "Business analyst with %d years of experience in reporting, forecasting and data quality checks."),
            List.of(
                    "A weekly sales dashboard shows a sudden 30 percent drop. How would you check whether the data or the business changed?",
                    "Describe a time you cleaned a messy dataset. What decisions did you make and how did you document them?",
                    "How would you explain the difference between correlation and causation to a manager, using an example from sales data?"));

    private static final RoleSpec FRONTEND = new RoleSpec(
            "Frontend Developer",
            "Build responsive interfaces with React, integrate REST APIs, and write maintainable, tested JavaScript.",
            List.of("JavaScript", "React", "HTML", "CSS", "REST APIs", "Git"),
            List.of("TypeScript", "Redux", "Jest", "Accessibility", "Figma"),
            List.of(
                    "Frontend developer with %d years of experience building responsive web interfaces.",
                    "Web developer with %d years of experience turning designs into fast, accessible user interfaces.",
                    "Software engineer with %d years of experience building single page applications."),
            List.of(
                    "How do you decide when to lift state up, use context, or use a state library in a React application?",
                    "A page feels slow when a long list renders. How would you find the cause and what would you change?",
                    "How do you make a form usable for keyboard and screen reader users?"));

    private static final RoleSpec DEVOPS = new RoleSpec(
            "DevOps Engineer",
            "Build and run the delivery pipeline for containerized services. Automate deployments, manage Kubernetes clusters on AWS, monitor reliability, and keep releases fast and safe.",
            List.of("Linux", "Docker", "Kubernetes", "CI/CD", "Git", "AWS"),
            List.of("Terraform", "Jenkins", "Prometheus", "Ansible", "Bash"),
            List.of(
                    "DevOps engineer with %d years of experience automating builds, deployments and infrastructure.",
                    "Platform engineer with %d years of experience running containerized services in production.",
                    "Site reliability engineer with %d years of experience improving uptime and release speed."),
            List.of(
                    "Describe a CI/CD pipeline you would build for a containerized service, from commit to production, including rollback.",
                    "A Kubernetes pod keeps restarting. Walk me through how you would diagnose it.",
                    "How do you keep secrets out of images and repositories in a deployment pipeline?"));

    private static final RoleSpec PRODUCT = new RoleSpec(
            "Product Manager",
            "Own the product roadmap for a web product. Run user research, work with engineers and designers, prioritize the backlog, track product analytics, and keep stakeholders aligned.",
            List.of("Roadmapping", "User Research", "Stakeholder Management", "Analytics", "Communication"),
            List.of("Agile", "Jira", "A/B Testing", "SQL", "Prioritization"),
            List.of(
                    "Product manager with %d years of experience shipping features for web and mobile products.",
                    "Associate product manager with %d years of experience working with design, engineering and customers.",
                    "Product owner with %d years of experience prioritizing backlogs and running discovery work."),
            List.of(
                    "How would you decide which three features go on next quarter's roadmap when everything seems important?",
                    "Describe how you would run user research to understand why customers stop using a product after the first week.",
                    "A key stakeholder asks for a feature you believe is a mistake. How do you respond?"));

    private static final RoleSpec SALES = new RoleSpec(
            "Sales Executive",
            "Drive new business for B2B accounts, manage a lead pipeline in a CRM, run product demos, and close deals while meeting monthly targets.",
            List.of("Negotiation", "CRM", "Lead Generation", "Communication", "Reporting"),
            List.of(),
            List.of(),
            List.of(
                    "Walk me through how you would qualify a new lead in the first conversation.",
                    "Tell me about a deal you almost lost and what you did to recover it.",
                    "How do you keep your pipeline accurate in the CRM when a quarter gets busy?"));

    private static final RoleSpec OPERATIONS = new RoleSpec(
            "Operations Manager",
            "Run daily warehouse and delivery operations, manage a team of supervisors, control budgets, and improve fulfilment times using data.",
            List.of("Logistics", "Team Management", "Budgeting", "Excel", "Process Improvement"),
            List.of(),
            List.of(),
            List.of(
                    "How would you reduce late deliveries by 20 percent without raising the budget?",
                    "Describe how you handle a supervisor who keeps missing targets.",
                    "Which three numbers would you check every morning to know whether operations are healthy, and why?"));

    private static final List<RoleSpec> VANGUARD_ROLES = List.of(BACKEND, DATA, FRONTEND, DEVOPS, PRODUCT);

    private static final List<String> FIRST_NAMES = List.of(
            "Aarav", "Ananya", "Ishaan", "Diya", "Vihaan", "Meera", "Kabir", "Riya", "Arjun", "Sneha",
            "Rohan", "Priya", "Karan", "Neha", "Aditya", "Pooja", "Rahul", "Kavya", "Siddharth", "Isha",
            "Nikhil", "Tanvi", "Varun", "Aditi", "Manish", "Shruti", "Yash", "Nisha", "Harsh", "Divya");

    private static final List<String> LAST_NAMES = List.of(
            "Sharma", "Verma", "Iyer", "Nair", "Mehta", "Singh", "Kapoor", "Rao", "Gupta", "Joshi",
            "Patel", "Reddy", "Bose", "Menon", "Chopra", "Desai", "Malhotra", "Pillai", "Saxena", "Bhatt");

    private static final List<String> SKILL_LINES = List.of(
            "Works with %s.",
            "Hands on skills include %s.",
            "Day to day tools and skills: %s.");

    private static final List<String> CLOSINGS = List.of(
            "Comfortable working in agile teams and mentoring junior colleagues.",
            "Enjoys solving problems and learning new tools quickly.",
            "Has presented project results to non technical stakeholders.",
            "Completed a final year project in this area.");

    private final OrganizationRepository organizationRepository;
    private final RecruiterRepository recruiterRepository;
    private final CandidateRepository candidateRepository;
    private final JobProfileRepository jobProfileRepository;
    private final EvaluationService evaluationService;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(OrganizationRepository organizationRepository,
                      RecruiterRepository recruiterRepository,
                      CandidateRepository candidateRepository,
                      JobProfileRepository jobProfileRepository,
                      EvaluationService evaluationService,
                      PasswordEncoder passwordEncoder) {
        this.organizationRepository = organizationRepository;
        this.recruiterRepository = recruiterRepository;
        this.candidateRepository = candidateRepository;
        this.jobProfileRepository = jobProfileRepository;
        this.evaluationService = evaluationService;
        this.passwordEncoder = passwordEncoder;
    }

    @Bean
    @Order(1)
    public CommandLineRunner seedDemoData() {
        return args -> {
            if (recruiterRepository.findByUsername("admin").isPresent()) {
                return;
            }

            Organization vanguard = createOrganization("Vanguard Demo Corp");
            createRecruiter("admin", "admin123", "Gauri Kansal", vanguard);
            TenantContext.runAs(vanguard.getId(), this::seedVanguardData);

            Organization helix = createOrganization("Helix Staffing");
            createRecruiter("helix", "helix123", "Helix Recruiter", helix);
            TenantContext.runAs(helix.getId(), this::seedHelixData);

            log.info("Demo data ready.");
        };
    }

    private void seedVanguardData() {
        Random random = new Random(2026); // fixed seed, so the demo is the same on every start

        Map<RoleSpec, JobProfile> jobs = new LinkedHashMap<>();
        for (RoleSpec role : VANGUARD_ROLES) {
            jobs.put(role, saveJob(role));
        }

        List<EvaluationRecord> evaluations = new ArrayList<>();

        // Hand written candidates, kept so the familiar names stay on screen.
        evaluations.add(evaluate(saveCandidate("Ananya Sharma", "ananya.sharma@example.com",
                "Backend developer with three years of experience building REST APIs in Java and Spring Boot. Designed PostgreSQL schemas, wrote optimized SQL, containerized services with Docker, and collaborated through Git pull requests."),
                jobs.get(BACKEND), BACKEND));
        evaluations.add(evaluate(saveCandidate("Rohan Mehta", "rohan.mehta@example.com",
                "Final year student who built a food ordering service in Java with Spring Boot and MySQL. Familiar with REST APIs and Git. Currently learning Docker."),
                jobs.get(BACKEND), BACKEND));
        evaluations.add(evaluate(saveCandidate("Priya Nair", "priya.nair@example.com",
                "Data analyst with two years of experience turning sales data into weekly reports. Strong SQL and Python for cleaning data, Tableau dashboards, and Excel modelling. Applied statistics for forecasting."),
                jobs.get(DATA), DATA));
        evaluations.add(evaluate(saveCandidate("Karan Verma", "karan.verma@example.com",
                "Frontend developer with React and JavaScript experience. Built responsive interfaces in HTML and CSS, integrated REST APIs, and used Git daily. Wrote component tests."),
                jobs.get(FRONTEND), FRONTEND));

        // These two are left without an evaluation on purpose, so Run Evaluation can be tried live.
        saveCandidate("Sneha Iyer", "sneha.iyer@example.com",
                "Full stack developer who works across Java Spring Boot services and React frontends. Comfortable with SQL, REST APIs and Git, and has deployed small projects with Docker.");
        saveCandidate("Vikram Singh", "vikram.singh@example.com",
                "Operations coordinator moving into tech. Completed an online Python course and built small scripts with Excel automation. Interested in data work.");

        Set<String> usedNames = new HashSet<>(List.of(
                "Ananya Sharma", "Rohan Mehta", "Priya Nair", "Karan Verma", "Sneha Iyer", "Vikram Singh"));

        Map<RoleSpec, Integer> generated = new LinkedHashMap<>();
        generated.put(BACKEND, 7);
        generated.put(DATA, 6);
        generated.put(FRONTEND, 6);
        generated.put(DEVOPS, 6);
        generated.put(PRODUCT, 5);

        generated.forEach((role, count) -> {
            for (int i = 0; i < count; i++) {
                String name = nextName(usedNames, random);
                Candidate candidate = saveCandidate(name, emailFor(name), buildResume(role, random));
                evaluations.add(evaluate(candidate, jobs.get(role), role));
            }
        });

        spreadAcrossStages(evaluations, random);
    }

    private void seedHelixData() {
        JobProfile sales = saveJob(SALES);
        JobProfile operations = saveJob(OPERATIONS);

        Candidate meera = saveCandidate("Meera Kapoor", "meera.kapoor@example.com",
                "Sales professional with four years in B2B software sales. Managed a lead pipeline in Salesforce CRM, ran weekly demos, negotiated annual contracts, and consistently exceeded quarterly targets. Strong communication and weekly reporting to leadership.");
        Candidate arjun = saveCandidate("Arjun Rao", "arjun.rao@example.com",
                "Operations supervisor with five years in e-commerce logistics. Led a team of twelve, managed a regional budget, improved dispatch times through process improvement, and built Excel dashboards for daily tracking.");
        saveCandidate("Divya Menon", "divya.menon@example.com",
                "Recent graduate with an internship in customer support. Good communication and teamwork, basic Excel, interested in a sales career.");

        EvaluationRecord meeraEvaluation = evaluate(meera, sales, SALES);
        EvaluationRecord arjunEvaluation = evaluate(arjun, operations, OPERATIONS);
        evaluationService.updateDecision(meeraEvaluation.getId(), EvaluationStatus.INTERVIEWING.name(), null);
        evaluationService.updateDecision(arjunEvaluation.getId(), EvaluationStatus.SCREENING.name(), null);
    }

    /** Better scores usually go further down the pipeline, with a little noise so it is not perfectly tidy. */
    private void spreadAcrossStages(List<EvaluationRecord> evaluations, Random random) {
        List<EvaluationRecord> ordered = new ArrayList<>(evaluations);
        ordered.sort(Comparator.comparingDouble(EvaluationRecord::getMatchScore).reversed());

        Map<EvaluationRecord, Double> sortKey = new IdentityHashMap<>();
        for (int i = 0; i < ordered.size(); i++) {
            sortKey.put(ordered.get(i), i + random.nextDouble() * 6 - 3);
        }
        ordered.sort(Comparator.comparingDouble(sortKey::get));

        for (int rank = 0; rank < ordered.size(); rank++) {
            EvaluationStatus stage = stageForRank(rank, ordered.size());
            if (stage != EvaluationStatus.APPLIED) {
                evaluationService.updateDecision(ordered.get(rank).getId(), stage.name(), null);
            }
        }
    }

    private EvaluationStatus stageForRank(int rank, int total) {
        double position = (double) rank / total;
        if (position < 0.09) return EvaluationStatus.HIRED;
        if (position < 0.21) return EvaluationStatus.OFFERED;
        if (position < 0.41) return EvaluationStatus.INTERVIEWING;
        if (position < 0.63) return EvaluationStatus.SCREENING;
        if (position < 0.88) return EvaluationStatus.APPLIED;
        return EvaluationStatus.REJECTED;
    }

    private String buildResume(RoleSpec role, Random random) {
        int years = 2 + random.nextInt(7);
        String intro = String.format(role.intros().get(random.nextInt(role.intros().size())), years);
        String skillLine = String.format(
                SKILL_LINES.get(random.nextInt(SKILL_LINES.size())), String.join(", ", pickSkills(role, random)));
        String closing = CLOSINGS.get(random.nextInt(CLOSINGS.size()));
        return intro + " " + skillLine + " " + closing;
    }

    /** Some candidates cover almost every required skill, some about half, and some only one or two. */
    private List<String> pickSkills(RoleSpec role, Random random) {
        List<String> required = new ArrayList<>(role.requiredSkills());
        Collections.shuffle(required, random);

        int roll = random.nextInt(100);
        int keep;
        if (roll < 30) {
            keep = required.size() - random.nextInt(2);
        } else if (roll < 75) {
            keep = Math.max(2, required.size() / 2 + random.nextInt(2));
        } else {
            keep = 1 + random.nextInt(2);
        }

        List<String> chosen = new ArrayList<>(required.subList(0, Math.min(keep, required.size())));
        List<String> extras = new ArrayList<>(role.extraSkills());
        Collections.shuffle(extras, random);
        chosen.addAll(extras.subList(0, 1 + random.nextInt(3)));
        Collections.shuffle(chosen, random);
        return chosen;
    }

    private String nextName(Set<String> used, Random random) {
        String name;
        do {
            name = FIRST_NAMES.get(random.nextInt(FIRST_NAMES.size()))
                    + " " + LAST_NAMES.get(random.nextInt(LAST_NAMES.size()));
        } while (!used.add(name));
        return name;
    }

    private String emailFor(String name) {
        return name.toLowerCase().replace(' ', '.') + "@example.com";
    }

    private EvaluationRecord evaluate(Candidate candidate, JobProfile job, RoleSpec role) {
        return evaluationService.evaluate(candidate.getId(), job.getId(), role.questions());
    }

    private Organization createOrganization(String name) {
        Organization organization = new Organization();
        organization.setName(name);
        return organizationRepository.save(organization);
    }

    private void createRecruiter(String username, String password, String fullName, Organization organization) {
        Recruiter recruiter = new Recruiter();
        recruiter.setUsername(username);
        recruiter.setPasswordHash(passwordEncoder.encode(password));
        recruiter.setFullName(fullName);
        recruiter.setOrganization(organization);
        recruiterRepository.save(recruiter);
    }

    private JobProfile saveJob(RoleSpec role) {
        JobProfile job = new JobProfile();
        job.setTitle(role.title());
        job.setDescription(role.description());
        job.setRequiredSkills(String.join(", ", role.requiredSkills()));
        return jobProfileRepository.save(job);
    }

    private Candidate saveCandidate(String name, String email, String resumeText) {
        Candidate candidate = new Candidate();
        candidate.setName(name);
        candidate.setEmail(email);
        candidate.setResumeText(resumeText);
        return candidateRepository.save(candidate);
    }
}