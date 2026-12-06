package server.control;

import java.util.List;

/**
 * Dependency Inversion view interface declared in {@code server.control} and implemented by
 * {@code ServerMonitorUI} in {@code server.boundary}.
 * Matches ServerMonitorView in ClassDiagram.puml.
 *
 * <p>Contract between Partner 2 ({@code CrisisSyncServer}) and Partner 4 ({@code ServerMonitorUI}).
 * Implementations must dispatch UI mutations onto the JavaFX Application Thread ({@code Platform.runLater}).
 */
public interface ServerMonitorView {

    /**
     * Replaces the live connected-clients table with the latest connection snapshot.
     *
     * @param rows current list of connected and disconnected client stations
     */
    void updateConnectedClientsTable(List<ClientConnectionViewData> rows);

    /**
     * Appends a timestamped entry to the Concurrency &amp; Audit Log area
     * (SELECT, UPDATE winner, Race Condition conflict, connect/disconnect).
     *
     * @param entry formatted log line
     */
    void appendConcurrencyLog(String entry);
}
