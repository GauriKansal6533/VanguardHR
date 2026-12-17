package com.gauri.vanguard_hr.service;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pulls a likely email and name out of resume text. The name is a best guess, so it can be edited later. */
@Component
public class ResumeFieldExtractor {

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern NAME_LINE = Pattern.compile("^[A-Za-z][A-Za-z.'-]*( [A-Za-z][A-Za-z.'-]*){1,3}$");
    private static final Set<String> NOT_A_NAME = Set.of(
            "resume", "curriculum", "vitae", "profile", "summary", "skills", "experience", "education",
            "developer", "engineer", "analyst", "manager", "contact", "objective");

    public String findEmail(String text) {
        Matcher matcher = EMAIL.matcher(text);
        return matcher.find() ? matcher.group().toLowerCase() : null;
    }

    public String guessName(String text, String fileName) {
        int checked = 0;
        for (String rawLine : text.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (++checked > 6) {
                break;
            }
            if (line.length() <= 40 && NAME_LINE.matcher(line).matches() && !containsKeyword(line)) {
                return titleCase(line);
            }
        }
        return nameFromFileName(fileName);
    }

    private boolean containsKeyword(String line) {
        for (String word : line.toLowerCase().split(" ")) {
            if (NOT_A_NAME.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private String nameFromFileName(String fileName) {
        String base = fileName == null ? "" : fileName;
        int dot = base.lastIndexOf('.');
        if (dot > 0) {
            base = base.substring(0, dot);
        }
        String cleaned = base
                .replaceAll("[_\\-.]+", " ")
                .replaceAll("(?i)\\b(resume|cv|updated|final|new)\\b", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return cleaned.isEmpty() ? "Unnamed candidate" : titleCase(cleaned);
    }

    private String titleCase(String text) {
        StringBuilder result = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (result.length() > 0) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1).toLowerCase());
        }
        return result.toString();
    }
}