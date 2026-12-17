package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.InsightsInput;
import com.gauri.vanguard_hr.dto.InsightsResult;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class InsightsGenerationService {

    private static final int MAX_RESUME_CHARS = 3500;

    private final ChatClient chatClient;
    private final AiRateLimiter rateLimiter;

    public InsightsGenerationService(ChatClient.Builder chatClientBuilder, AiRateLimiter rateLimiter) {
        this.chatClient = chatClientBuilder.build();
        this.rateLimiter = rateLimiter;
    }

    public InsightsResult generate(InsightsInput input) {
        String resume = input.resumeText() == null ? "" : input.resumeText();
        if (resume.length() > MAX_RESUME_CHARS) {
            resume = resume.substring(0, MAX_RESUME_CHARS);
        }

        String prompt = """
                You are an assistant helping a recruiter review one candidate for one role.
                Use ONLY the information in the resume text below. If something is not stated, say that it is not stated.
                Never guess or comment on the candidate's gender, age, ethnicity, religion, nationality, marital status, health or family situation. Never treat the candidate's name or school as evidence of quality. Judge skills and experience only.

                Role: %s
                Role description: %s
                Required skills found in the resume: %s
                Required skills not found in the resume: %s
                Automatic match score: %d percent

                Resume text:
                %s

                Return a JSON object with these fields:
                summary: at most 2 sentences describing the candidate's experience that is relevant to this role.
                strengths: exactly 3 short strings, each naming one strength that the resume gives evidence for.
                risks: exactly 3 short strings, each naming one gap or one point to verify in the interview, for example a missing required skill or a vague claim.
                standout: one sentence on the most distinctive thing about this candidate compared with a typical applicant for this role.
                """.formatted(
                input.jobTitle(),
                input.jobDescription(),
                listOrNone(input.matchedSkills()),
                listOrNone(input.missingSkills()),
                input.scorePercent(),
                resume);

        rateLimiter.acquire();

        InsightsResult raw = chatClient.prompt()
                .user(prompt)
                .call()
                .entity(InsightsResult.class);

        return clean(raw);
    }

    private InsightsResult clean(InsightsResult raw) {
        if (raw == null || raw.summary() == null || raw.summary().isBlank()) {
            throw new IllegalStateException("The model returned no summary.");
        }
        return new InsightsResult(
                tidy(raw.summary()), tidyList(raw.strengths()), tidyList(raw.risks()), tidy(raw.standout()));
    }

    private String tidy(String text) {
        return text == null ? "" : text.replace("`", "").replace("\n", " ").trim();
    }

    private List<String> tidyList(List<String> items) {
        if (items == null) {
            return List.of();
        }
        return items.stream().map(this::tidy).filter(item -> !item.isEmpty()).limit(3).toList();
    }

    private String listOrNone(List<String> items) {
        return items == null || items.isEmpty() ? "none" : String.join(", ", items);
    }
}