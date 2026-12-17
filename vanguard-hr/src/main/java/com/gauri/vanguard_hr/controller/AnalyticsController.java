package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.dto.AnalyticsDTO;
import com.gauri.vanguard_hr.service.AnalyticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping
    public AnalyticsDTO get() {
        return analyticsService.build();
    }
}