package com.gauri.vanguard_hr.service;

import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces personal details in free text with placeholders. Pattern based, so it can miss things. */
@Component
public class ResumeRedactor {

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern LINK = Pattern.compile(
            "(?i)\\b(?:https?://\\S+|www\\.\\S+|(?:linkedin|github|gitlab|twitter|facebook|instagram|behance)\\.com/\\S*)");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s().-]{7,}\\d");
    private static final Pattern DATE_OF_BIRTH = Pattern.compile(
            "(?i)\\b(?:date of birth|d\\.o\\.b\\.?|dob|born on)[ \\t]*[:\\-]?[ \\t]*[0-9A-Za-z ,/.-]{0,24}");
    private static final Pattern PERSONAL_FIELD = Pattern.compile(
            "(?i)\\b(gender|sex|marital status|religion|nationality|caste)[ \\t]*[:\\-][ \\t]*[A-Za-z ]{1,25}");
    private static final Pattern AGE = Pattern.compile(
            "(?i)\\bage[ \\t]*[:\\-][ \\t]*\\d{1,2}\\b|\\b\\d{2}[ \\t]*years?[ \\t]*old\\b");
    private static final Pattern TITLE = Pattern.compile("\\b(?:Mr|Mrs|Ms|Miss|Mx|Shri|Smt)\\b\\.?");
    private static final Pattern GENDER_WORD = Pattern.compile(
            "(?i)\\b(?:male|female|man|woman|men|women|boy|girl|gentleman|lady)\\b");
    private static final Pattern PRONOUN = Pattern.compile(
            "(?i)\\b(?:he|she|him|her|hers|his|himself|herself)\\b");
    private static final Pattern INSTITUTION = Pattern.compile(
            "\\b(?:[A-Z][A-Za-z.&'\\u2019-]*[ \\t]+){0,4}(?:University|College|Institute|Institution|Academy|School)\\b"
                    + "(?:[ \\t]+of[ \\t]+[A-Z][A-Za-z.&'\\u2019-]*(?:[ \\t]+[A-Z][A-Za-z.&'\\u2019-]*){0,3})?");
    private static final Pattern INSTITUTION_ABBREVIATION = Pattern.compile(
            "\\b(?:IIT|NIT|IIIT|IIM|BITS|NSIT|DTU|VIT|SRM|MIT)\\b(?:[ \\t]+[A-Z][a-z]+)?");

    public String redact(String text, String candidateName) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String result = text;
        result = EMAIL.matcher(result).replaceAll("[EMAIL]");
        result = LINK.matcher(result).replaceAll("[LINK]");
        result = redactPhones(result);
        result = DATE_OF_BIRTH.matcher(result).replaceAll("[DATE OF BIRTH]");
        result = PERSONAL_FIELD.matcher(result).replaceAll("$1: [REDACTED]");
        result = AGE.matcher(result).replaceAll("[AGE]");
        result = redactName(result, candidateName);
        result = TITLE.matcher(result).replaceAll("[TITLE]");
        result = INSTITUTION.matcher(result).replaceAll("[INSTITUTION]");
        result = INSTITUTION_ABBREVIATION.matcher(result).replaceAll("[INSTITUTION]");
        result = GENDER_WORD.matcher(result).replaceAll("[GENDER]");
        result = PRONOUN.matcher(result).replaceAll("[PRONOUN]");
        return result;
    }

    /** Only long digit runs are treated as phone numbers, so years and counts are left alone. */
    private String redactPhones(String text) {
        Matcher matcher = PHONE.matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String match = matcher.group();
            long digits = match.chars().filter(Character::isDigit).count();
            matcher.appendReplacement(result, Matcher.quoteReplacement(digits >= 9 ? "[PHONE]" : match));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private String redactName(String text, String name) {
        if (name == null || name.isBlank()) {
            return text;
        }
        String result = text;
        for (String part : name.trim().split("\\s+")) {
            if (part.length() >= 2) {
                result = Pattern.compile("(?i)\\b" + Pattern.quote(part) + "\\b").matcher(result).replaceAll("[NAME]");
            }
        }
        return result;
    }
}