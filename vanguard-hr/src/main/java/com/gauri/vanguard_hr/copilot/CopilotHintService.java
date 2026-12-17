package com.gauri.vanguard_hr.copilot;

import com.gauri.vanguard_hr.dto.CopilotHint;
import com.gauri.vanguard_hr.service.AiRateLimiter;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CopilotHintService {

    private static final int MAX_TEXT_CHARS = 240;

    private final ChatClient chatClient;
    private final AiRateLimiter rateLimiter;

    public CopilotHintService(ChatClient.Builder chatClientBuilder, AiRateLimiter rateLimiter) {
        this.chatClient = chatClientBuilder.build();
        this.rateLimiter = rateLimiter;
    }

    public CopilotHint generate(String jobTitle, List<String> matched, List<String> missing, List<String> recentLines) {
        String prompt = """
                You are a real time assistant for a recruiter who is interviewing a candidate right now.
                Role: %s
                Required skills the candidate's resume shows: %s
                Required skills the resume does not show: %s

                Recent conversation, oldest first. Lines starting with INTERVIEWER are the recruiter's words and lines starting with CANDIDATE are the candidate's words:
                %s

                Return a JSON object with exactly two string fields named suggestedQuestion and complianceTip, and nothing else.
                suggestedQuestion: one short follow up question the interviewer could ask next. It must build on what the candidate just said, or probe one of the missing required skills. It must be about skills, experience or work behaviour only. At most 30 words.
                complianceTip: one short sentence of guidance, only if the interviewer's recent questions or the conversation drifted toward age, gender, marital or family status, religion, caste, nationality or origin, health, disability, appearance or political views. If nothing like that came up, use an empty string.
                Never mention or guess the candidate's name, gender, age, background or school.
                """.formatted(
                clean(jobTitle),
                clean(String.join(", ", matched)),
                clean(String.join(", ", missing)),
                clean(String.join("\n", recentLines)));

        rateLimiter.acquire();

        CopilotHint raw = chatClient.prompt()
                .user(prompt)
                .call()
                .entity(CopilotHint.class);

        if (raw == null) {
            throw new IllegalStateException("The model returned no hint.");
        }
        return new CopilotHint(tidy(raw.suggestedQuestion()), tidy(raw.complianceTip()));
    }

    /** Spring AI treats curly braces as template variables, so they are replaced before the text goes in. */
    private String clean(String text) {
        return text == null || text.isBlank() ? "none" : text.replace('{', '(').replace('}', ')').trim();
    }

    private String tidy(String text) {
        if (text == null) {
            return "";
        }
        String cleaned = text.replace("`", "").replace("\n", " ").trim();
        return cleaned.length() > MAX_TEXT_CHARS ? cleaned.substring(0, MAX_TEXT_CHARS) : cleaned;
    }
}