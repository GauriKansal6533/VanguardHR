package com.gauri.vanguard_hr.service;

import java.util.List;

/** Makes text safe to place inside a prompt. Spring AI treats curly braces in a prompt as template variables. */
final class PromptText {

    private PromptText() {
    }

    static String clean(String text) {
        if (text == null) {
            return "";
        }
        return text.replace('{', '(').replace('}', ')').trim();
    }

    static String list(List<String> items) {
        return items == null || items.isEmpty() ? "none" : clean(String.join(", ", items));
    }
}