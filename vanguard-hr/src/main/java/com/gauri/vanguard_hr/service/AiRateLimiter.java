package com.gauri.vanguard_hr.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Spaces out calls to the AI model so a burst of work cannot break the free tier's per minute limit. */
@Component
public class AiRateLimiter {

    private final long minIntervalMs;
    private long nextSlot = 0;

    public AiRateLimiter(@Value("${vanguardhr.ai.min-interval-ms:2500}") long minIntervalMs) {
        this.minIntervalMs = minIntervalMs;
    }

    public synchronized void acquire() {
        long now = System.currentTimeMillis();
        long start = Math.max(now, nextSlot);
        nextSlot = start + minIntervalMs;
        long wait = start - now;
        if (wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}