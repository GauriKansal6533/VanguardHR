package com.gauri.vanguard_hr.copilot;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Single use tickets that let the browser open a WebSocket without putting the login token in the address. */
@Service
public class WsTicketService {

    private static final long LIFETIME_MS = 30_000;

    public record Ticket(Long organizationId, String username, Long evaluationId, long expiresAt) {
    }

    private final Map<String, Ticket> tickets = new ConcurrentHashMap<>();

    public String issue(Long organizationId, String username, Long evaluationId) {
        long now = System.currentTimeMillis();
        tickets.values().removeIf(ticket -> ticket.expiresAt() < now);
        String id = UUID.randomUUID().toString();
        tickets.put(id, new Ticket(organizationId, username, evaluationId, now + LIFETIME_MS));
        return id;
    }

    /** Removes the ticket as it is read, so it can only ever be used once. */
    public Optional<Ticket> consume(String id) {
        if (id == null) {
            return Optional.empty();
        }
        Ticket ticket = tickets.remove(id);
        if (ticket == null || ticket.expiresAt() < System.currentTimeMillis()) {
            return Optional.empty();
        }
        return Optional.of(ticket);
    }
}