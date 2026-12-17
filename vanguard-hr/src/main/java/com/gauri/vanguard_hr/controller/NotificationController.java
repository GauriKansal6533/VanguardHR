package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.service.NotificationService;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        // The organization and the user both come from the signed login token, never from the request.
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return notificationService.subscribe(TenantContext.require(), authentication.getName());
    }
}