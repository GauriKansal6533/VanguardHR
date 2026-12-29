package com.gauri.vanguard_hr.copilot;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.beans.factory.annotation.Value;


@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    @Value("${app.frontend.url:http://localhost:5173}")
private String frontendUrl;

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
                .setAllowedOrigins(frontendUrl);
    }
}