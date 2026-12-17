package com.gauri.vanguard_hr.dto;

public record NotificationEvent(String type, String level, String message, Long evaluationId) {
}