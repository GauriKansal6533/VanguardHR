package com.gauri.vanguard_hr.copilot;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final CopilotWebSocketHandler handler;
    private final CopilotHandshakeInterceptor interceptor;

    public WebSocketConfig(CopilotWebSocketHandler handler, CopilotHandshakeInterceptor interceptor) {
        this.handler = handler;
        this.interceptor = interceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/copilot")
                .addInterceptors(interceptor)
                .setAllowedOriginPatterns("http://localhost:5173");
    }
}