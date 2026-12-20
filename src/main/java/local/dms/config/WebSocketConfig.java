package local.dms.config;

import local.dms.controller.ssh.SshTerminalHandler;
import local.dms.service.ssh.SshService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;

/** Registers the SSH terminal WebSocket endpoint and sizes the servlet WebSocket container. */
@Configuration
@EnableWebSocket
@ConditionalOnWebApplication
public class WebSocketConfig implements WebSocketConfigurer {
    private final SshService ssh;
    private final JsonMapper json;
    private final Duration idle;

    public WebSocketConfig(
            SshService ssh, JsonMapper json, @Value("${dms.ssh.idle-minutes:30}") long idleMinutes) {
        this.ssh = ssh;
        this.json = json;
        this.idle = Duration.ofMinutes(idleMinutes);
    }

    // Same-origin only (Spring default without allowed origins); SecurityConfig limits it to ADMIN.
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new SshTerminalHandler(ssh, json, idle), "/api/ssh/terminal");
    }

    @Bean
    ServletServerContainerFactoryBean webSocketContainer() {
        var container = new ServletServerContainerFactoryBean();
        // Tomcat allocates both buffers per socket up front; the client sends input in 32 KB chunks.
        container.setMaxTextMessageBufferSize(16 * 1024);
        container.setMaxBinaryMessageBufferSize(64 * 1024);
        // The client pings every 30 s, so a socket silent for 2 minutes belongs to a dead browser.
        container.setMaxSessionIdleTimeout(120_000L);
        return container;
    }
}
