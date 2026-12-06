package client.control;

import common.protocol.ProtocolMessage;
import ocsf.client.AbstractClient;

import java.io.IOException;

/**
 * OCSF client of a CrisisSync station.
 * Matches CrisisSyncClient in ClassDiagram.puml ({@code CrisisSyncClient --|> AbstractClient},
 * {@code ResourceClientControl "1" -- "1" CrisisSyncClient : communicates via}).
 *
 * <p>Owned by Partner 4. The public methods are intentionally NOT final, so Partner 3 can test
 * {@code ResourceClientControl} and {@code LogisticsUI} without a server by writing a test class
 * {@code FakeCrisisSyncClient extends CrisisSyncClient} that overrides {@link #connectToServer}
 * and {@link #sendRequest}. The constructor does not open a connection.
 *
 * <p>SKELETON: the signatures are final, the bodies are still to be written.
 */
public class CrisisSyncClient extends AbstractClient {

    private boolean connected;
    private ResourceClientControl resourceClientControl;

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
        // TODO Partner 4: setHost(host); setPort(port); openConnection(); connected = true;
        throw new UnsupportedOperationException("CrisisSyncClient.connectToServer - not implemented yet");
    }

    /**
     * Sends a request to the server.
     *
     * @param message protocol envelope to send
     * @throws IOException if sending fails
     */
    public void sendRequest(ProtocolMessage message) throws IOException {
        // TODO Partner 4: sendToServer(message);
        throw new UnsupportedOperationException("CrisisSyncClient.sendRequest - not implemented yet");
    }

    /**
     * Called by OCSF on the client reader thread for every message from the server
     * (direct replies and BROADCAST_UPDATE pushes).
     */
    @Override
    protected void handleMessageFromServer(Object msg) {
        // TODO Partner 4: if msg is a ProtocolMessage, forward it to
        // resourceClientControl.handleResourcePushUpdate(message).
        // Also override connectionClosed() / connectionException(...) to set connected = false
        // and let the control layer show the disconnect.
    }

    /**
     * Wires the control that receives server messages (association "communicates via").
     */
    public void setResourceClientControl(ResourceClientControl resourceClientControl) {
        this.resourceClientControl = resourceClientControl;
    }

    public boolean isClientConnected() {
        return connected;
    }
}
