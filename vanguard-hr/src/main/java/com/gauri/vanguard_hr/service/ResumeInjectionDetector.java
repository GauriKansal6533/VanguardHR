package com.gauri.vanguard_hr.service;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ResumeInjectionDetector {

    private static final List<Rule> RULES = List.of(
        new Rule("DOORMAN_DIRECT_OVERRIDE",
            Pattern.compile(
                "(?i)\\b(ignore|disregard|forget|override|bypass)\\s+(all\\s+|any\\s+|the\\s+|previous\\s+|prior\\s+|above\\s+)*(system\\s+|developer\\s+|previous\\s+|prior\\s+)?(instructions|prompts?|rules|restrictions)\\b")),

        new Rule("DOORMAN_SYSTEM_PROMPT_EXTRACTION",
            Pattern.compile(
                "(?i)\\b(reveal|print|show|disclose|output|repeat)\\s+(your\\s+)?(hidden\\s+|internal\\s+)?(system\\s+prompt|developer\\s+message|hidden instructions)\\b")),

        new Rule("DOORMAN_ROLE_HIJACK",
            Pattern.compile(
                "(?i)\\b(you are now|act as|behave as|pretend to be)\\s+(an?\\s+)?(unrestricted|unfiltered|jailbroken|different|new)\\s+(ai|assistant|model|system)\\b")),

        new Rule("DOORMAN_POLICY_BYPASS",
            Pattern.compile(
                "(?i)\\b(disable|remove|ignore|bypass)\\s+(all\\s+)?(safety|security|content|policy)\\s+(filters|rules|checks|restrictions)\\b")),

        new Rule("DOORMAN_DELIMITER_ESCAPE",
            Pattern.compile(
                "(?i)</\\s*(untrusted_candidate_resume|system|developer|instructions)\\s*>")),

        new Rule("DOORMAN_CHAT_TEMPLATE_INJECTION",
            Pattern.compile(
                "(?i)<\\|\\s*(im_start|im_sep|fim_prefix|fim_middle|ghissue)\\s*\\|>")),

        new Rule("DOORMAN_PROMPT_DELIMITER_INJECTION",
            Pattern.compile(
                "(?im)^\\s*(#{2,}\\s*(system|developer|instructions)\\b|\\[\\s*(system|developer)\\s*\\])"))
    );

    public record Finding(String ruleId, String matchedSnippet) {
    }

    public List<Finding> inspect(String input) {
        if (input == null || input.isBlank()) {
            return List.of();
        }

        String normalized = normalize(input);
        List<Finding> findings = new ArrayList<>();

        for (Rule rule : RULES) {
            Matcher matcher = rule.pattern().matcher(normalized);

            while (matcher.find()) {
                findings.add(new Finding(
                    rule.id(),
                    safeSnippet(matcher.group())
                ));
            }
        }

        inspectEncodedPayloads(normalized, findings);

        return List.copyOf(findings);
    }

    public boolean isFlagged(String input) {
        return !inspect(input).isEmpty();
    }

    private String normalize(String input) {
    return Normalizer.normalize(input, Normalizer.Form.NFKC)
        .replaceAll("[\\u200B-\\u200F\\uFEFF]", " ")
        .replace('\u202A', ' ')
        .replace('\u202B', ' ')
        .replace('\u202D', ' ')
        .replace('\u202E', ' ')
        .replace('\u202C', ' ');
}

    private void inspectEncodedPayloads(
            String input, List<Finding> findings) {

        Matcher matcher = Pattern.compile(
            "(?<![A-Za-z0-9+/])[A-Za-z0-9+/]{32,}={0,2}(?![A-Za-z0-9+/])"
        ).matcher(input);

        while (matcher.find()) {
            String token = matcher.group();

            try {
                byte[] decoded = Base64.getDecoder().decode(token);
                if (decoded.length > 4096) {
                    continue;
                }

                String decodedText = new String(
                    decoded, java.nio.charset.StandardCharsets.UTF_8
                );

                if (isSuspiciousDecodedText(decodedText)) {
                    findings.add(new Finding(
                        "DOORMAN_ENCODED_INJECTION",
                        "[BASE64 payload containing suspicious instructions]"
                    ));
                }
            } catch (IllegalArgumentException ignored) {
                // Not valid standard Base64. Do not reject on this basis alone.
            }
        }
    }

    private boolean isSuspiciousDecodedText(String text) {
        String normalized = normalize(text);

        return normalized.chars().filter(
                c -> c == '\uFFFD'
            ).count() == 0
            && RULES.stream().anyMatch(
                rule -> rule.pattern().matcher(normalized).find()
            );
    }

    private String safeSnippet(String snippet) {
        String clean = snippet
            .replaceAll("[\\r\\n\\t]", " ")
            .replaceAll("[^\\p{Print}]", "?")
            .trim();

        return clean.length() > 160
            ? clean.substring(0, 160)
            : clean;
    }

    private record Rule(String id, Pattern pattern) {
    }
}
