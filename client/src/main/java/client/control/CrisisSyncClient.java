package client.control;

import il.ac.braude.ocsfplus.client.EnhancedClient;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * OCSF+ client of a CrisisSync station.
 * Matches CrisisSyncClient in ClassDiagram.puml ({@code CrisisSyncClient --|> EnhancedClient},
 * {@code ResourceClientControl "1" -- "1" CrisisSyncClient : communicates via}).
 *
 * <p>Inherits {@link #sendRequest(Enum, java.io.Serializable)}, {@link #onPush(Enum, java.util.function.Consumer)},
 * {@link #setOnDisconnected(java.util.function.Consumer)}, {@link #disconnect()} and {@link #isConnected()} from
 * {@link EnhancedClient} / {@code AbstractClient}.
 *
 * <p>Callback ownership &amp; testing contract:
 * <ul>
 *   <li>{@code CrisisSyncClient} does <strong>not</strong> register {@code onPush} listeners itself;
 *       domain controls such as {@link ResourceClientControl} register their own {@code onPush} listeners
 *       in their constructors (so callbacks are never delivered twice and no {@code setResourceClientControl}
 *       setter is needed).</li>
 *   <li>{@code EnhancedClient} keeps a single {@code setOnDisconnected} callback. It is registered exactly once,
 *       by {@code ClientLauncher}, which forwards the event to the screens. Controls never overwrite it.</li>
 *   <li>Controls do not poll connection state: a {@code sendRequest} call made while disconnected fails the
 *       returned {@code CompletableFuture} with an {@link IOException}.</li>
 *   <li>In unit tests, {@code FakeCrisisSyncClient extends CrisisSyncClient} can invoke
 *       {@code protected handleMessageFromServer(MessageEnvelope)} directly to exercise the real
 *       {@code CompletableFuture} correlation and {@code onPush} dispatch without a live server.</li>
 * </ul>
 *
 * <p>Owned by Partner 4. The constructor does not open a connection.
 */
public class CrisisSyncClient extends EnhancedClient {

    private static final int MIN_PORT = 1;
    private static final int MAX_PORT = 65535;

    /** Default time the server has to complete the OCSF handshake after the TCP connection is accepted. */
    static final long DEFAULT_HANDSHAKE_TIMEOUT_MILLIS = 10_000;

    private static final int IDLE = 0;
    private static final int CONNECTING = 1;
    private static final int TIMED_OUT = 2;

    private final long handshakeTimeoutMillis;
    private final AtomicInteger handshakeState = new AtomicInteger(IDLE);
    /** Makes "time out + close the socket" one step, so the state is not reset to IDLE half-way through it. */
    private final Object handshakeLock = new Object();

    public CrisisSyncClient() {
        // host and port are entered by the user in LoginUI and passed to connectToServer (never hardcode localhost)
        this(DEFAULT_HANDSHAKE_TIMEOUT_MILLIS);
    }

    /**
     * Test constructor with a custom handshake timeout.
     *
     * @param handshakeTimeoutMillis how long {@link #connectToServer} waits for the server's handshake
     */
    CrisisSyncClient(long handshakeTimeoutMillis) {
        super(null, 0);
        if (handshakeTimeoutMillis <= 0) {
            throw new IllegalArgumentException("handshakeTimeoutMillis must be positive: " + handshakeTimeoutMillis);
        }
        this.handshakeTimeoutMillis = handshakeTimeoutMillis;
    }

    /**
     * Connects to the server at the host and port entered in {@code LoginUI}.
     *
     * <p>Blocking call (opens a TCP socket): {@code LoginUI} calls it on a background thread so the
     * JavaFX Application Thread stays responsive. When it returns, the OCSF reader thread is running and
     * replies / pushes start arriving in {@code EnhancedClient.handleMessageFromServer}.
     *
     * <p>Calling it again with the same address while connected does nothing. Asking for a different address
     * while connected is rejected: the station must disconnect first.
     *
     * @param host server IP address or host name
     * @param port server TCP port (1-65535)
     * @throws IOException              if the connection cannot be opened (server down, wrong IP/port, firewall)
     * @throws IllegalArgumentException if the host is blank or the port is out of range
     * @throws IllegalStateException    if already connected to a different server
     */
    public void connectToServer(String host, int port) throws IOException {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Server host must not be empty");
        }
        if (port < MIN_PORT || port > MAX_PORT) {
            throw new IllegalArgumentException("Server port must be between " + MIN_PORT + " and " + MAX_PORT
                    + ": " + port);
        }
        String targetHost = host.trim();

        synchronized (this) {
            if (isConnected()) {
                if (targetHost.equals(getHost()) && port == getPort()) {
                    return;
                }
                throw new IllegalStateException("Already connected to " + getHost() + ":" + getPort()
                        + " - disconnect before connecting to " + targetHost + ":" + port);
            }
            setHost(targetHost);
            setPort(port);
            connectWithHandshakeTimeout(targetHost, port);
        }
    }

    /**
     * Opens the connection, but gives up if the server accepts the TCP connection and then never answers.
     *
     * <p>OCSF's {@code openConnection} waits for the server's stream header with no time limit. If the port is open
     * but the server is not serving it (for example its accept loop stopped), the station would stay on
     * "Connecting..." forever. A watchdog closes the half-open socket after the timeout, which ends the wait with
     * an {@link IOException} that {@code LoginUI} shows as a normal connection error.
     */
    private void connectWithHandshakeTimeout(String targetHost, int port) throws IOException {
        handshakeState.set(CONNECTING);
        Thread watchdog = Thread.ofPlatform().daemon().name("CrisisSync-HandshakeWatchdog").unstarted(() -> {
            try {
                Thread.sleep(handshakeTimeoutMillis);
            } catch (InterruptedException finishedInTime) {
                return;
            }
            synchronized (handshakeLock) {
                if (handshakeState.compareAndSet(CONNECTING, TIMED_OUT)) {
                    try {
                        closeConnection(); // closes the socket, which unblocks the waiting handshake read
                    } catch (IOException ignored) {
                        // the socket is already gone - nothing more to close
                    }
                }
            }
        });
        watchdog.start();
        try {
            connect();
            if (!handshakeState.compareAndSet(CONNECTING, IDLE)) {
                throw handshakeTimeout(targetHost, port, null);
            }
        } catch (IOException ex) {
            if (handshakeState.get() == TIMED_OUT) {
                throw handshakeTimeout(targetHost, port, ex);
            }
            throw ex;
        } finally {
            watchdog.interrupt();
            synchronized (handshakeLock) {
                handshakeState.set(IDLE);
            }
        }
    }

    private IOException handshakeTimeout(String targetHost, int port, IOException cause) {
        return new IOException("Server at " + targetHost + ":" + port + " accepted the connection but did not answer within "
                + (handshakeTimeoutMillis / 1000.0) + " s - restart the server and try again", cause);
    }

    /**
     * A socket closed by the handshake watchdog is reported by {@link #connectToServer} as an {@link IOException};
     * it is not a lost session, so the disconnect callback (which sends a working station back to LoginUI) is not
     * called for it.
     */
    @Override
    protected void connectionClosed() {
        if (handshakeState.get() != IDLE) {
            return;
        }
        super.connectionClosed();
    }
}
