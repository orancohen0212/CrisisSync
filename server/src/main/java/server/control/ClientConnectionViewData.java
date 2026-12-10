package server.control;

import java.util.Objects;

/**
 * Immutable view model representing a connected or disconnected client station in {@code ServerMonitorUI}.
 * Matches ClientConnectionViewData in ClassDiagram.puml.
 */
public final class ClientConnectionViewData {
    private final String clientId;
    private final String hostName;
    private final String ipAddress;
    private final boolean connected;

    public ClientConnectionViewData(String clientId, String hostName, String ipAddress, boolean connected) {
        this.clientId = clientId != null ? clientId : "UNKNOWN";
        this.hostName = hostName != null ? hostName : "Unknown";
        this.ipAddress = ipAddress != null ? ipAddress : "Unknown";
        this.connected = connected;
    }

    /**
     * Temporary backward-compatible constructor until {@code CrisisSyncServer} migrates to
     * {@code EnhancedServer.onClientConnected(String clientId, ConnectionToClient)} and passes {@code clientId}.
     *
     * @deprecated Pass the logical {@code clientId} via {@link #ClientConnectionViewData(String, String, String, boolean)}.
     */
    @Deprecated(forRemoval = true)
    public ClientConnectionViewData(String hostName, String ipAddress, boolean connected) {
        this("UNKNOWN", hostName, ipAddress, connected);
    }

    public String getClientId() {
        return clientId;
    }

    public String getHostName() {
        return hostName;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public boolean isConnected() {
        return connected;
    }

    /**
     * Human-readable connection state for JavaFX TableView columns.
     */
    public String getStatusText() {
        return connected ? "CONNECTED" : "DISCONNECTED";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ClientConnectionViewData that)) {
            return false;
        }
        return connected == that.connected
                && Objects.equals(clientId, that.clientId)
                && Objects.equals(hostName, that.hostName)
                && Objects.equals(ipAddress, that.ipAddress);
    }

    @Override
    public int hashCode() {
        return Objects.hash(clientId, hostName, ipAddress, connected);
    }

    @Override
    public String toString() {
        return "ClientConnectionViewData{"
                + "clientId='" + clientId + '\''
                + ", hostName='" + hostName + '\''
                + ", ipAddress='" + ipAddress + '\''
                + ", status=" + getStatusText()
                + '}';
    }
}
