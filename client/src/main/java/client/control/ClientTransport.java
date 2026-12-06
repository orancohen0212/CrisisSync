package client.control;

import common.protocol.ProtocolMessage;

import java.io.IOException;
import java.util.function.Consumer;

/**
 * Transport contract decoupling {@code ResourceClientControl} (Partner 3) from the concrete
 * OCSF client {@code CrisisSyncClient} (Partner 2).
 *
 * <p>Partner 2 implements {@code CrisisSyncClient extends AbstractClient implements ClientTransport}
 * (matching {@code connectToServer} and {@code sendRequest} in ClassDiagram.puml).
 * Partner 3 can test {@code LoginUI}, {@code LogisticsUI}, and {@code ResourceClientControl}
 * locally using an in-memory stub implementation without requiring a live OCSF server.
 */
public interface ClientTransport {

    /**
     * Opens a TCP/IP connection to the server at the dynamically entered host and port.
     * Host must NEVER be hardcoded to localhost.
     *
     * @param host server IP address or hostname entered in {@code LoginUI}
     * @param port server TCP port entered in {@code LoginUI}
     * @throws IOException if the connection cannot be established
     */
    void connectToServer(String host, int port) throws IOException;

    /**
     * Closes the active connection to the server.
     *
     * @throws IOException if closing the connection fails
     */
    void disconnect() throws IOException;

    /**
     * Returns {@code true} if the client is currently connected to the server.
     */
    boolean isConnected();

    /**
     * Serializes and sends a {@link ProtocolMessage} to the server.
     *
     * @param message protocol envelope to transmit
     * @throws IOException if transmission fails
     */
    void sendRequest(ProtocolMessage message) throws IOException;

    /**
     * Registers the callback invoked whenever a {@link ProtocolMessage} arrives from the server
     * (direct responses and {@code BROADCAST_UPDATE} pushes).
     *
     * @param handler message consumer in the client control layer
     */
    void setMessageHandler(Consumer<ProtocolMessage> handler);

    /**
     * Registers the callback invoked if the server connection closes or drops unexpectedly.
     *
     * @param handler disconnect reason consumer
     */
    void setDisconnectHandler(Consumer<String> handler);
}
