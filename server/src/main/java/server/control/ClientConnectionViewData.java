package server.control;

import java.util.Objects;

/**
 * Immutable view model representing a connected or disconnected client station in {@code ServerMonitorUI}.
 * Matches ClientConnectionViewData in ClassDiagram.puml.
 */
public final class ClientConnectionViewData {
    private final String hostName;
    private final String ipAddress;
    private final boolean connected;

    public ClientConnectionViewData(String hostName, String ipAddress, boolean connected) {
        this.hostName = hostName != null ? hostName : "Unknown";
        this.ipAddress = ipAddress != null ? ipAddress : "Unknown";
        this.connected = connected;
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
                && Objects.equals(hostName, that.hostName)
                && Objects.equals(ipAddress, that.ipAddress);
    }

    @Override
    public int hashCode() {
        return Objects.hash(hostName, ipAddress, connected);
    }

    @Override
    public String toString() {
        return "ClientConnectionViewData{"
                + "hostName='" + hostName + '\''
                + ", ipAddress='" + ipAddress + '\''
                + ", status=" + getStatusText()
                + '}';
    }
}
