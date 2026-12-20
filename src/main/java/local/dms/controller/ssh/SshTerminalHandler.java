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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Text frames carry JSON control messages, binary frames carry terminal bytes. The first text
 * frame opens the connection: {session} or {host, port, username, password}, plus {cols, rows}.
 */
public class SshTerminalHandler extends AbstractWebSocketHandler {
    private static final String CONNECTION = "ssh.connection";
    private static final String SHELL = "ssh.shell";
    private static final String SENDER = "ssh.sender";
    private static final String OUTPUT = "ssh.output";
    private static final String PENDING = "ssh.pending";
    private static final String ACTIVE = "ssh.active";
    private static final long PENDING_LIMIT = 1024 * 1024;

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(SshTerminalHandler.class);

    private final SshService ssh;
    private final JsonMapper json;
    private final Duration idle;

    /** {@code idle}: a shell with neither keystrokes nor output for this long is closed. */
    public SshTerminalHandler(SshService ssh, JsonMapper json, Duration idle) {
        this.ssh = ssh;
        this.json = json;
        this.idle = idle;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        var attributes = session.getAttributes();
        attributes.put(SENDER, new ConcurrentWebSocketSessionDecorator(session, 30_000, 1024 * 1024));
        // Terminal output is sent from this socket's own virtual thread, never from the MINA IO
        // threads that all SSH connections share: a slow browser then blocks only itself.
        attributes.put(OUTPUT, Executors.newSingleThreadExecutor(Thread.ofVirtual().name("ssh-output").factory()));
        attributes.put(PENDING, new AtomicLong());
        attributes.put(ACTIVE, new AtomicLong(System.nanoTime()));
    }

    private static AtomicLong counter(WebSocketSession session, String name) {
        return (AtomicLong) session.getAttributes().get(name);
    }

    private static void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException ignored) {
            // The socket is already gone.
        }
    }

    /**
     * Queues terminal output for the browser. Over 1 MB still unsent means the browser cannot keep
     * up, so the socket is closed instead of growing the heap.
     */
    private static void output(WebSocketSession session, byte[] bytes) {
        if (!session.isOpen()) return;
        var pending = counter(session, PENDING);
        if (pending.addAndGet(bytes.length) > PENDING_LIMIT) {
            pending.addAndGet(-bytes.length);
            closeQuietly(session, CloseStatus.SESSION_NOT_RELIABLE);
            return;
        }
        try {
            ((ExecutorService) session.getAttributes().get(OUTPUT)).execute(() -> {
                try {
                    if (session.isOpen()) sender(session).sendMessage(new BinaryMessage(bytes));
                } catch (IOException | RuntimeException e) {
                    closeQuietly(session, CloseStatus.SESSION_NOT_RELIABLE);
                } finally {
                    pending.addAndGet(-bytes.length);
                }
            });
        } catch (RejectedExecutionException closed) {
            pending.addAndGet(-bytes.length);
        }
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
     *
     * <p>The browser pings every 30 s, so the idle check runs here: a shell with neither keystrokes
     * nor output for {@code idle} is closed. Running commands that print (tail -f) stay open.
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        JsonNode body = json.readTree(message.getPayload());
        int cols = size(body.path("cols"), 80), rows = size(body.path("rows"), 24);
        var shell = (ChannelShell) session.getAttributes().get(SHELL);
        if (shell != null) {
            if (System.nanoTime() - counter(session, ACTIVE).get() > idle.toNanos()) {
                send(session, Map.of("type", "error", "message",
                        "Closed after " + idle.toMinutes() + " minutes without activity."));
                session.close(CloseStatus.GOING_AWAY);
                return;
            }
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
            String text = e.getStatusCode().value() != 429 ? "Invalid or unknown session."
                    : "user".equals(e.getReason())
                            ? "You already have the maximum number of open SSH connections. Close a tab and try again."
                            : "Too many open SSH connections on the server. Close a tab and try again.";
            send(session, Map.of("type", "error", "message", text));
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
                    public void write(byte[] b, int off, int len) {
                        counter(session, ACTIVE).set(System.nanoTime());
                        output(session, Arrays.copyOfRange(b, off, off + len));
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
        counter(session, ACTIVE).set(System.nanoTime());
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
        // Without shutdown the output thread would wait for work forever: one zombie per socket.
        if (session.getAttributes().get(OUTPUT) instanceof ExecutorService output) output.shutdownNow();
        var id = session.getAttributes().get(CONNECTION);
        if (id instanceof String value && !value.isEmpty()) ssh.close(value);
    }
}
