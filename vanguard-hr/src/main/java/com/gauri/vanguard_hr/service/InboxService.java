package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.exception.BadRequestException;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.Candidate;
import com.gauri.vanguard_hr.model.EmailDirection;
import com.gauri.vanguard_hr.model.EmailMessage;
import com.gauri.vanguard_hr.repository.CandidateRepository;
import com.gauri.vanguard_hr.repository.EmailMessageRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class InboxService {

    private static final String ORGANIZATION_ADDRESS = "recruiting@vanguardhr.example";
    private static final Pattern ANGLE_ADDRESS = Pattern.compile("<([^>\\s]+@[^>\\s]+)>");
    private static final Pattern BARE_ADDRESS = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private record ScriptedEmail(String from, String subject, String body) {
    }

    /** A fixed script, so the demo is the same every time. */
    private static final List<ScriptedEmail> SCRIPT = List.of(
            new ScriptedEmail("Karan Verma <karan.verma@example.com>", "Question about the role",
                    "Hi, could you tell me whether the Frontend Developer role is remote or hybrid? Also, how many interview rounds should I expect?"),
            new ScriptedEmail("Ananya Sharma <ananya.sharma@example.com>", "Re: Offer discussion",
                    "Thank you for the offer. I would like to discuss the start date and ask whether the joining bonus can be reviewed."),
            new ScriptedEmail("priya.nair@example.com", "Documents attached",
                    "Hello, as requested I am sharing my portfolio link and two references. Let me know if you need anything else."),
            new ScriptedEmail("Rohan Mehta <rohan.mehta@example.com>", "Thanks for the update",
                    "Thank you for letting me know about the next stage. I will prepare for the technical round."),
            new ScriptedEmail("TalentBridge Agency <partners@talentbridge.example.org>", "Agency partnership offer",
                    "We place senior engineers and would like to discuss a trial placement. Reply if you would like our candidate list."),
            new ScriptedEmail("Sneha Iyer <sneha.iyer@example.com>", "Re: Interview availability",
                    "Hello, thank you for reaching out. I am available on Thursday afternoon or Friday morning. Please let me know what suits you."),
            new ScriptedEmail("Someone New <someone.new@example.net>", "Resume for any open role",
                    "Please find my resume. I am interested in any backend or data role you have open."),
            new ScriptedEmail("Vikram Singh <vikram.singh@example.com>", "Withdrawing my application",
                    "Thank you for the opportunity, but I have accepted another offer and would like to withdraw my application."));

    private final EmailMessageRepository emailMessageRepository;
    private final CandidateRepository candidateRepository;
    private final Map<Long, Integer> nextScriptIndex = new ConcurrentHashMap<>();

    public InboxService(EmailMessageRepository emailMessageRepository, CandidateRepository candidateRepository) {
        this.emailMessageRepository = emailMessageRepository;
        this.candidateRepository = candidateRepository;
    }

    public List<EmailMessage> recent() {
        return emailMessageRepository.findTop100ByOrderByReceivedAtDescIdDesc();
    }

    public List<EmailMessage> forCandidate(Long candidateId) {
        candidateRepository.findOneById(candidateId)
                .orElseThrow(() -> new NotFoundException("Candidate not found."));
        return emailMessageRepository.findByCandidateIdOrderByReceivedAtAscIdAsc(candidateId);
    }

    /** The mock inbox. Delivers the next scripted email, or the whole script, and returns how many arrived. */
    public int simulate(String mode) {
        int count = "all".equalsIgnoreCase(mode) ? SCRIPT.size() : 1;
        Long organizationId = TenantContext.require();

        synchronized (nextScriptIndex) {
            int index = nextScriptIndex.getOrDefault(organizationId, 0);
            for (int i = 0; i < count; i++) {
                ScriptedEmail mail = SCRIPT.get(index % SCRIPT.size());
                receive(mail.from(), mail.subject(), mail.body());
                index++;
            }
            nextScriptIndex.put(organizationId, index);
        }
        return count;
    }

    /** Reads the sender out of the From line, matches it to a candidate by email, and logs the message. */
    public EmailMessage receive(String rawFrom, String subject, String body) {
        String address = extractAddress(rawFrom);
        Optional<Candidate> candidate = address == null
                ? Optional.empty()
                : candidateRepository.findFirstByEmailIgnoreCase(address);

        EmailMessage email = new EmailMessage();
        email.setDirection(EmailDirection.INBOUND);
        email.setFromAddress(address != null ? address : rawFrom);
        email.setToAddress(ORGANIZATION_ADDRESS);
        email.setSubject(subject);
        email.setBody(body);
        email.setCandidateId(candidate.map(Candidate::getId).orElse(null));
        return emailMessageRepository.save(email);
    }

    /** Logs a reply to a candidate. Nothing is actually sent. */
    public EmailMessage logOutbound(Long candidateId, String subject, String body) {
        Candidate candidate = candidateRepository.findOneById(candidateId)
                .orElseThrow(() -> new NotFoundException("Candidate not found."));
        if (candidate.getEmail() == null || candidate.getEmail().isBlank()) {
            throw new BadRequestException("This candidate has no email address.");
        }
        if (subject == null || subject.isBlank() || body == null || body.isBlank()) {
            throw new BadRequestException("Write a subject and a message.");
        }

        EmailMessage email = new EmailMessage();
        email.setDirection(EmailDirection.OUTBOUND);
        email.setFromAddress(ORGANIZATION_ADDRESS);
        email.setToAddress(candidate.getEmail());
        email.setSubject(subject.trim());
        email.setBody(body.trim());
        email.setCandidateId(candidateId);
        return emailMessageRepository.save(email);
    }

    private String extractAddress(String rawFrom) {
        if (rawFrom == null) {
            return null;
        }
        Matcher angle = ANGLE_ADDRESS.matcher(rawFrom);
        if (angle.find()) {
            return angle.group(1).toLowerCase();
        }
        Matcher bare = BARE_ADDRESS.matcher(rawFrom);
        return bare.find() ? bare.group().toLowerCase() : null;
    }
}