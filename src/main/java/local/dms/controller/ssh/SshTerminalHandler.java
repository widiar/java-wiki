package local.dms.controller.ssh;

import local.dms.service.ssh.SshService;

import org.apache.sshd.client.channel.ChannelShell;
import org.apache.sshd.common.channel.PtyChannelConfiguration;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/**
 * Text frames carry JSON control messages, binary frames carry terminal bytes. The first text
 * frame opens the connection: {session} or {host, port, username, password}, plus {cols, rows}.
 */
public class SshTerminalHandler extends AbstractWebSocketHandler {
    private static final String CONNECTION = "ssh.connection";
    private static final String SHELL = "ssh.shell";
    private static final String SENDER = "ssh.sender";

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(SshTerminalHandler.class);

    private final SshService ssh;
    private final JsonMapper json;

    public SshTerminalHandler(SshService ssh, JsonMapper json) {
        this.ssh = ssh;
        this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        // Output beyond 1 MB unsent (a stalled browser) closes the socket instead of growing the heap.
        session.getAttributes()
                .put(SENDER, new ConcurrentWebSocketSessionDecorator(session, 30_000, 1024 * 1024));
    }

    private static WebSocketSession sender(WebSocketSession session) {
        return (WebSocketSession) session.getAttributes().get(SENDER);
    }

    private void send(WebSocketSession session, Map<String, ?> message) throws IOException {
        sender(session).sendMessage(new TextMessage(json.writeValueAsString(message)));
    }

    private static int size(JsonNode node, int fallback) {
        int value = node.asInt(fallback);
        return value > 0 && value <= 1000 ? value : fallback;
    }

    /**
     * Control messages. Once the shell is open only {@code {type: "resize", cols, rows}} is accepted.
     * Before that, the first message connects; later ones are ignored while the connect runs.
     *
     * <p>Reply sequence: {@code ready} (connection id, label, host, port, home dir), then terminal
     * output as binary frames. Failures send {@code error} or {@code hostKeyChanged} and close.
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        JsonNode body = json.readTree(message.getPayload());
        int cols = size(body.path("cols"), 80), rows = size(body.path("rows"), 24);
        var shell = (ChannelShell) session.getAttributes().get(SHELL);
        if (shell != null) {
            if ("resize".equals(body.path("type").asString(""))) shell.sendWindowChange(cols, rows);
            return;
        }
        if (session.getAttributes().containsKey(CONNECTION)) return;
        // Empty marker: a connect is in progress, so a second "open" message is ignored.
        session.getAttributes().put(CONNECTION, "");
        String owner = session.getPrincipal().getName();
        SshService.Connection connection;
        try {
            String id = body.path("session").asString(null);
            connection =
                    ssh.connect(
                            owner,
                            new SshService.OpenRequest(
                                    id == null ? null : UUID.fromString(id),
                                    body.path("host").asString(null),
                                    body.path("port").isMissingNode() ? null : body.path("port").asInt(),
                                    body.path("username").asString(null),
                                    body.path("password").asString(null)));
        } catch (SshService.HostKeyChanged e) {
            send(session, Map.of("type", "hostKeyChanged", "fingerprint", e.fingerprint));
            session.close(CloseStatus.NORMAL);
            return;
        } catch (ResponseStatusException e) {
            send(session, Map.of("type", "error", "message", e.getStatusCode().value() == 429
                    ? "Too many open SSH connections on the server. Close a tab and try again."
                    : "Invalid or unknown session."));
            session.close(CloseStatus.NORMAL);
            return;
        } catch (IllegalArgumentException e) {
            send(session, Map.of("type", "error", "message", "Invalid or unknown session."));
            session.close(CloseStatus.NORMAL);
            return;
        } catch (IOException | RuntimeException e) {
            String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            // No credentials in the log: owner and reason only, so operators can see why connects fail.
            LOG.warn("SSH connect failed for {}: {}", owner, reason);
            send(session, Map.of("type", "error", "message", "Connection failed: " + reason));
            session.close(CloseStatus.NORMAL);
            return;
        }
        session.getAttributes().put(CONNECTION, connection.id());
        // The browser left while we were connecting: do not leak the SSH connection.
        if (!session.isOpen()) {
            ssh.close(connection.id());
            return;
        }
        var pty = new PtyChannelConfiguration();
        pty.setPtyType("xterm-256color");
        pty.setPtyColumns(cols);
        pty.setPtyLines(rows);
        var channel = connection.session().createShellChannel(pty, Map.of());
        OutputStream out =
                new OutputStream() {
                    @Override
                    public void write(int b) throws IOException {
                        write(new byte[] {(byte) b}, 0, 1);
                    }

                    @Override
                    public void write(byte[] b, int off, int len) throws IOException {
                        if (session.isOpen())
                            sender(session).sendMessage(new BinaryMessage(Arrays.copyOfRange(b, off, off + len)));
                    }
                };
        channel.setOut(out);
        channel.setErr(out);
        String home;
        try {
            home = ssh.home(owner, connection.id());
        } catch (ResponseStatusException e) {
            home = "/";
        }
        // Send ready before the shell opens: the client resets its screen on ready.
        send(
                session,
                Map.of(
                        "type", "ready",
                        "id", connection.id(),
                        "label", connection.label(),
                        "host", connection.host(),
                        "port", connection.port(),
                        "home", home));
        try {
            channel.open().verify(Duration.ofSeconds(15));
        } catch (IOException e) {
            send(session, Map.of("type", "error", "message", "Cannot open shell."));
            session.close(CloseStatus.NORMAL);
            return;
        }
        session.getAttributes().put(SHELL, channel);
        channel.addCloseFutureListener(f -> {
            try {
                session.close(CloseStatus.NORMAL);
            } catch (IOException ignored) {
                // The socket is already gone.
            }
        });
    }

    /** Keystrokes from xterm.js, written to the shell's stdin. */
    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) throws IOException {
        var shell = (ChannelShell) session.getAttributes().get(SHELL);
        if (shell == null) return;
        var in = shell.getInvertedIn();
        var payload = message.getPayload();
        byte[] bytes = new byte[payload.remaining()];
        payload.get(bytes);
        in.write(bytes);
        in.flush();
    }

    /** Closing the tab or socket also closes its SSH connection. */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        var id = session.getAttributes().get(CONNECTION);
        if (id instanceof String value && !value.isEmpty()) ssh.close(value);
    }
}
