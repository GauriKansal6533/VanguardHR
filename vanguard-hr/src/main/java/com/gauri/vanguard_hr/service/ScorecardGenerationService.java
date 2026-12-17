package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.ScorecardInput;
import com.gauri.vanguard_hr.dto.ScorecardResult;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class ScorecardGenerationService {

    private static final int MAX_TRANSCRIPT_CHARS = 9000;
    private static final Set<String> RECOMMENDATIONS = Set.of("ADVANCE", "HOLD", "DO_NOT_ADVANCE");

    private final ChatClient chatClient;
    private final AiRateLimiter rateLimiter;

    public ScorecardGenerationService(ChatClient.Builder chatClientBuilder, AiRateLimiter rateLimiter) {
        this.chatClient = chatClientBuilder.build();
        this.rateLimiter = rateLimiter;
    }

    public ScorecardResult generate(ScorecardInput input) {
        String transcript = input.transcript();
        if (transcript.length() > MAX_TRANSCRIPT_CHARS) {
            transcript = transcript.substring(transcript.length() - MAX_TRANSCRIPT_CHARS);
        }

        String prompt = """
                You are helping a recruiter write a fair, evidence based summary of one interview.
                Use ONLY the transcript below. Lines starting with CANDIDATE are the candidate's words. Lines starting with INTERVIEWER are the interviewer's words and are not evidence about the candidate.
                Judge skills, experience and communication only. Never infer or mention the candidate's gender, age, background, health, family situation or origin.
                If the candidate gave fewer than 4 answers, say that the interview was too short to judge and keep every rating at 3.

                Role: %s
                Required skills the resume shows: %s
                Required skills the resume does not show: %s
                Number of candidate answers: %d

                Transcript:
                %s

                Return a JSON object with these fields:
                overallRating: an integer from 1 to 5.
                communication: an integer from 1 to 5 for how clearly the candidate explained things.
                technicalDepth: an integer from 1 to 5 for the depth of the technical answers, judged against the role.
                strengths: at most 3 short strings, each backed by something the candidate said.
                concerns: at most 3 short strings, each naming a gap or a claim that needs checking.
                recommendation: exactly one of ADVANCE, HOLD or DO_NOT_ADVANCE.
                summary: at most 3 sentences.
                """.formatted(
                PromptText.clean(input.jobTitle()),
                PromptText.list(input.matchedSkills()),
                PromptText.list(input.missingSkills()),
                input.answerCount(),
                PromptText.clean(transcript));

        rateLimiter.acquire();

        ScorecardResult raw = chatClient.prompt()
                .user(prompt)
                .call()
                .entity(ScorecardResult.class);

        return clean(raw);
    }

    private ScorecardResult clean(ScorecardResult raw) {
        if (raw == null || raw.summary() == null || raw.summary().isBlank()) {
            throw new IllegalStateException("The model returned no summary.");
        }
        String recommendation = raw.recommendation() == null ? "" : raw.recommendation().trim().toUpperCase();
        return new ScorecardResult(
                rating(raw.overallRating()),
                rating(raw.communication()),
                rating(raw.technicalDepth()),
                tidyList(raw.strengths()),
                tidyList(raw.concerns()),
                RECOMMENDATIONS.contains(recommendation) ? recommendation : "HOLD",
                tidy(raw.summary()));
    }

    private int rating(Integer value) {
        return value == null ? 3 : Math.max(1, Math.min(5, value));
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
}