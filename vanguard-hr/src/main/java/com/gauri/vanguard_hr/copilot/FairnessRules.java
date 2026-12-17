package com.gauri.vanguard_hr.copilot;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** Spots interview questions about topics that should not influence hiring. Instant, free, and no AI involved. */
@Component
public class FairnessRules {

    public record Finding(String topic, String tip) {
    }

    private record Rule(String topic, Pattern pattern, String tip) {
    }

    private static Rule rule(String topic, String regex, String tip) {
        return new Rule(topic, Pattern.compile("(?i)" + regex), tip);
    }

    private static final List<Rule> RULES = List.of(
            rule("age",
                    "\\b(how old|your age|date of birth|when were you born|what year were you born)\\b",
                    "Age came up. It is not related to the job and can lead to bias. Ask about skills and experience instead."),
            rule("family",
                    "\\b(married|marital|husband|wife|spouse|boyfriend|girlfriend|pregnan\\w*|(have|got) (any )?(kids|children)|start a family|plan(ning)? to have (kids|children|a baby))\\b",
                    "Marital or family status came up. Do not ask about it. If availability matters, ask whether the candidate can meet the role's schedule."),
            rule("religion",
                    "\\b(religion|religious|caste|which community|church|temple|mosque|gurudwara)\\b",
                    "Religion or caste came up. It is not related to the job. Ask about skills and experience instead."),
            rule("origin",
                    "\\b(where are you (really )?from|native place|your nationality|your accent|mother tongue|ethnic\\w*)\\b",
                    "Origin or nationality came up. It is not related to the job. If work authorization matters, ask it neutrally of every candidate."),
            rule("health",
                    "\\b(disabilit\\w*|medical condition|health (problem|issue|condition)s?|any illness|mental health)\\b",
                    "Health or disability came up. Do not ask about it. Ask whether the candidate can perform the role's duties, with or without adjustments."),
            rule("gender",
                    "\\b(your gender|are you a (man|woman)|how tall|how much do you weigh|your appearance)\\b",
                    "Gender or appearance came up. It is not related to the job. Ask about skills and experience instead."),
            rule("politics",
                    "\\b(political (views|party)|who did you vote|which party do you)\\b",
                    "Political views came up. They are not related to the job. Ask about skills and experience instead."));

    public Optional<Finding> check(String text) {
        for (Rule rule : RULES) {
            if (rule.pattern().matcher(text).find()) {
                return Optional.of(new Finding(rule.topic(), rule.tip()));
            }
        }
        return Optional.empty();
    }
}