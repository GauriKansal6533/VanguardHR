package com.gauri.vanguard_hr.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class QuestionGenerationService {

    private final ChatClient chatClient;
    private final AiRateLimiter rateLimiter;

    public QuestionGenerationService(ChatClient.Builder chatClientBuilder, AiRateLimiter rateLimiter) {
        this.chatClient = chatClientBuilder.build();
        this.rateLimiter = rateLimiter;
    }

    public List<String> generateQuestions(String jobTitle, String skillGapSummary) {
        String prompt = """
                You are an expert technical interviewer. A recruiter is evaluating a candidate for the role: %s

                Candidate evaluation summary: %s

                Generate exactly 3 targeted technical screening questions for this candidate, based on their matched and missing skills.
                Respond with ONLY the 3 questions, one per line, no numbering, no bullet points, no markdown formatting or backticks, no extra commentary.
                """.formatted(jobTitle, skillGapSummary);

        rateLimiter.acquire();

        String response = chatClient.prompt()
                .user(prompt)
                .call()
                .content();

        return Arrays.stream(response.split("\n"))
                .map(line -> line.replace("`", "").trim())
                .filter(line -> !line.isBlank())
                .limit(3)
                .toList();
    }
}