package client.control;

import il.ac.braude.ocsfplus.client.EnhancedClient;

import java.io.IOException;

/**
 * OCSF+ client of a CrisisSync station.
 * Matches CrisisSyncClient in ClassDiagram.puml ({@code CrisisSyncClient --|> EnhancedClient},
 * {@code ResourceClientControl "1" -- "1" CrisisSyncClient : communicates via}).
 *
 * <p>Inherits {@link #sendRequest(Enum, java.io.Serializable)}, {@link #onPush(Enum, java.util.function.Consumer)},
 * {@link #setOnDisconnected(java.util.function.Consumer)}, and {@link #isConnected()} from
 * {@link EnhancedClient} / {@code AbstractClient}.
 *
 * <p>Callback ownership &amp; testing contract:
 * <ul>
 *   <li>{@code CrisisSyncClient} does <strong>not</strong> register {@code onPush} listeners itself;
 *       domain controls such as {@link ResourceClientControl} register their own {@code onPush} listeners
 *       in their constructors (so callbacks are never delivered twice and no {@code setResourceClientControl}
 *       setter is needed).</li>
 *   <li>{@code isClientConnected()} is intentionally omitted because {@link #isConnected()} is {@code final}
 *       on {@code AbstractClient}. Controls do not poll connection state; disconnected {@code sendRequest}
 *       calls fail the returned {@code CompletableFuture} with an {@link IOException}.</li>
 *   <li>In unit tests, {@code FakeCrisisSyncClient extends CrisisSyncClient} can invoke
 *       {@code protected handleMessageFromServer(MessageEnvelope)} directly to exercise the real
 *       {@code CompletableFuture} correlation and {@code onPush} dispatch without a live server.</li>
 * </ul>
 *
 * <p>Owned by Partner 4. The constructor does not open a connection.
 *
 * <p>SKELETON: the signatures are final, the bodies are still to be written.
 */
public class CrisisSyncClient extends EnhancedClient {

    public CrisisSyncClient() {
        // host and port are entered by the user in LoginUI and passed to connectToServer (never hardcode localhost)
        super(null, 0);
    }

    /**
     * Connects to the server at the host and port entered in {@code LoginUI}.
     *
     * @param host server IP address or host name
     * @param port server TCP port
     * @throws IOException if the connection cannot be opened
     */
    public void connectToServer(String host, int port) throws IOException {
        // TODO Partner 4: setHost(host); setPort(port); connect();
        throw new UnsupportedOperationException("CrisisSyncClient.connectToServer - not implemented yet");
    }
}
