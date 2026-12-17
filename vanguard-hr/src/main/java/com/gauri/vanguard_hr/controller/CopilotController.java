package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.copilot.WsTicketService;
import com.gauri.vanguard_hr.exception.BadRequestException;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/copilot")
public class CopilotController {

    private final WsTicketService ticketService;
    private final EvaluationRecordRepository evaluationRecordRepository;

    public CopilotController(WsTicketService ticketService, EvaluationRecordRepository evaluationRecordRepository) {
        this.ticketService = ticketService;
        this.evaluationRecordRepository = evaluationRecordRepository;
    }

    /** Gives the browser a single use ticket for one interview. It expires after 30 seconds. */
    @PostMapping("/ticket")
    public Map<String, Object> ticket(@RequestBody Map<String, Long> body) {
        Long evaluationId = body.get("evaluationId");
        if (evaluationId == null) {
            throw new BadRequestException("Choose a candidate to interview.");
        }
        // Tenant filtered, so another organization's evaluation gives a 404.
        evaluationRecordRepository.findOneById(evaluationId)
                .orElseThrow(() -> new NotFoundException("Evaluation not found."));

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String ticket = ticketService.issue(TenantContext.require(), authentication.getName(), evaluationId);
        return Map.of("ticket", ticket, "expiresInSeconds", 30);
    }
}