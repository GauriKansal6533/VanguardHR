package com.gauri.vanguard_hr.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class SkillMatchingService {

    public record SkillMatchResult(
            List<String> matchedSkills,
            List<String> missingSkills) {

        public double overlapRatio() {
            int total = matchedSkills.size() + missingSkills.size();

            return total == 0
                    ? 0.0
                    : (double) matchedSkills.size() / total;
        }
    }

    public SkillMatchResult matchSkills(
            String requiredSkillsCsv,
            String resumeText) {

        List<String> requiredSkills = parseSkills(requiredSkillsCsv);

        String normalizedResume = normalize(resumeText);

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        for (String skill : requiredSkills) {
            if (isSkillPresent(skill, normalizedResume)) {
                matched.add(skill);
            } else {
                missing.add(skill);
            }
        }

        return new SkillMatchResult(matched, missing);
    }

    private boolean isSkillPresent(
            String requiredSkill,
            String normalizedResume) {

        String skill = normalize(requiredSkill);

        // Direct match
        if (containsPhrase(normalizedResume, skill)) {
            return true;
        }

        // Recognize common equivalent terms
        return switch (skill) {
            case "rest apis", "rest api", "restful apis",
                    "restful api" ->
                    containsPhrase(normalizedResume, "rest")
                            && (containsPhrase(normalizedResume, "api")
                            || containsPhrase(normalizedResume, "apis")
                            || containsPhrase(normalizedResume, "restful"));

            case "git" ->
                    containsPhrase(normalizedResume, "git")
                            || containsPhrase(normalizedResume, "github")
                            || containsPhrase(normalizedResume, "gitlab");

            case "spring boot" ->
                    containsPhrase(normalizedResume, "spring boot");

            case "sql" ->
                    containsPhrase(normalizedResume, "sql")
                            || containsPhrase(normalizedResume, "mysql")
                            || containsPhrase(normalizedResume, "postgresql")
                            || containsPhrase(normalizedResume, "postgres");

            default -> false;
        };
    }

    private boolean containsPhrase(
            String text,
            String phrase) {

        String paddedText = " " + text + " ";
        String paddedPhrase = " " + phrase + " ";

        return paddedText.contains(paddedPhrase);
    }

    private String normalize(String text) {
        if (text == null) {
            return "";
        }

        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9+#.]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private List<String> parseSkills(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }

        List<String> skills = new ArrayList<>();

        for (String skill : csv.split(",")) {
            String trimmed = skill.trim();

            if (!trimmed.isEmpty()) {
                skills.add(trimmed);
            }
        }

        return skills;
    }
}

