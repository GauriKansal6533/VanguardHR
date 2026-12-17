package com.gauri.vanguard_hr.copilot;

import com.gauri.vanguard_hr.dto.CopilotHint;
import com.gauri.vanguard_hr.repository.EvaluationRecordRepository;
import com.gauri.vanguard_hr.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Receives finished sentences from the browser. Each message is the speaker, a tab, and the text:
 * INTERVIEWER or CANDIDATE, or CONTROL followed by HINTS_ON or HINTS_OFF.
 * Replies are small JSON messages: ready, compliance, hint and notice.
 */
@Component
public class CopilotWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(CopilotWebSocketHandler.class);

    private static final int MIN_NEW_CHARS = 150;
    private static final long MIN_HINT_INTERVAL_MS = 20_000;
    private static final long TIP_COOLDOWN_MS = 60_000;
    private static final int MAX_LINES = 12;
    private static final int MAX_LINE_CHARS = 1000;

    private record JobContext(String jobTitle, List<String> matched, List<String> missing) {
    }

    private static final class State {
        final WebSocketSession socket;
        final JobContext job;
        final Deque<String> lines = new ArrayDeque<>();
        final Map<String, Long> lastTipAt = new HashMap<>();
        int newChars;
        long lastHintAt;
        boolean inFlight;
        boolean hintsEnabled = true;
        boolean pausedNoticeSent;

        State(WebSocketSession socket, JobContext job) {
            this.socket = socket;
            this.job = job;
        }
    }

    private final Map<String, State> states = new ConcurrentHashMap<>();
    private final EvaluationRecordRepository evaluationRecordRepository;
    private final FairnessRules fairnessRules;
    private final CopilotHintService hintService;
    private final ThreadPoolTaskExecutor aiExecutor;
    private final TransactionTemplate transactionTemplate;

    public CopilotWebSocketHandler(EvaluationRecordRepository evaluationRecordRepository,
                                   FairnessRules fairnessRules,
                                   CopilotHintService hintService,
                                   @Qualifier("aiTaskExecutor") ThreadPoolTaskExecutor aiExecutor,
                                   PlatformTransactionManager transactionManager) {
        this.evaluationRecordRepository = evaluationRecordRepository;
        this.fairnessRules = fairnessRules;
        this.hintService = hintService;
        this.aiExecutor = aiExecutor;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long organizationId = (Long) session.getAttributes().get("organizationId");
        Long evaluationId = (Long) session.getAttributes().get("evaluationId");

        JobContext job = TenantContext.callAs(organizationId, () -> loadJob(evaluationId));
        if (job == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        State state = new State(new ConcurrentWebSocketSessionDecorator(session, 10_000, 64 * 1024), job);
        states.put(session.getId(), state);
        send(state, JsonText.object("type", "ready", "job", job.jobTitle()));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        State state = states.get(session.getId());
        if (state == null) {
            return;
        }

        String payload = message.getPayload();
        int tab = payload.indexOf('\t');
        if (tab < 0) {
            return;
        }
        String speaker = payload.substring(0, tab);
        String text = payload.substring(tab + 1).trim();

        if (speaker.equals("CONTROL")) {
            synchronized (state) {
                state.hintsEnabled = !text.equals("HINTS_OFF");
            }
            return;
        }
        if ((!speaker.equals("INTERVIEWER") && !speaker.equals("CANDIDATE")) || text.isEmpty()) {
            return;
        }
        if (text.length() > MAX_LINE_CHARS) {
            text = text.substring(0, MAX_LINE_CHARS);
        }

        synchronized (state) {
            state.lines.addLast(speaker + ": " + text);
            while (state.lines.size() > MAX_LINES) {
                state.lines.removeFirst();
            }
            state.newChars += text.length();
        }

        checkFairness(state, text);
        maybeRequestHint(state);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        states.remove(session.getId());
    }

    /** The instant check. It runs on every sentence and never calls the AI model. */
    private void checkFairness(State state, String text) {
        fairnessRules.check(text).ifPresent(finding -> {
            long now = System.currentTimeMillis();
            synchronized (state) {
                Long last = state.lastTipAt.get(finding.topic());
                if (last != null && now - last < TIP_COOLDOWN_MS) {
                    return;
                }
                state.lastTipAt.put(finding.topic(), now);
            }
            send(state, JsonText.object("type", "compliance", "tip", finding.tip()));
        });
    }

    /** At most one AI hint is requested at a time, and only when there is enough new conversation. */
    private void maybeRequestHint(State state) {
        List<String> recent;
        synchronized (state) {
            long now = System.currentTimeMillis();
            if (!state.hintsEnabled || state.inFlight
                    || state.newChars < MIN_NEW_CHARS || now - state.lastHintAt < MIN_HINT_INTERVAL_MS) {
                return;
            }
            state.inFlight = true;
            state.newChars = 0;
            recent = new ArrayList<>(state.lines);
        }

        try {
            aiExecutor.execute(() -> runHint(state, recent));
        } catch (TaskRejectedException e) {
            synchronized (state) {
                state.inFlight = false;
            }
        }
    }

    private void runHint(State state, List<String> recent) {
        try {
            CopilotHint hint = hintService.generate(
                    state.job.jobTitle(), state.job.matched(), state.job.missing(), recent);
            if (!hint.suggestedQuestion().isEmpty() || !hint.complianceTip().isEmpty()) {
                send(state, JsonText.object("type", "hint",
                        "suggestedQuestion", hint.suggestedQuestion(),
                        "complianceTip", hint.complianceTip()));
            }
        } catch (Exception e) {
            log.warn("Copilot hint failed: {}", e.getMessage());
            boolean sendNotice;
            synchronized (state) {
                sendNotice = !state.pausedNoticeSent;
                state.pausedNoticeSent = true;
            }
            if (sendNotice) {
                send(state, JsonText.object("type", "notice",
                        "message", "AI hints are paused for now. The fairness check and the question bank still work."));
            }
        } finally {
            synchronized (state) {
                state.inFlight = false;
                state.lastHintAt = System.currentTimeMillis();
            }
        }
    }

    private JobContext loadJob(Long evaluationId) {
        return transactionTemplate.execute(status -> evaluationRecordRepository.findOneById(evaluationId)
                .map(record -> new JobContext(
                        record.getJobProfile().getTitle(),
                        new ArrayList<>(record.getMatchedSkills()),
                        new ArrayList<>(record.getMissingSkills())))
                .orElse(null));
    }

    private void send(State state, String json) {
        try {
            state.socket.sendMessage(new TextMessage(json));
        } catch (IOException | RuntimeException e) {
            log.debug("Could not send to a copilot session: {}", e.getMessage());
        }
    }
}