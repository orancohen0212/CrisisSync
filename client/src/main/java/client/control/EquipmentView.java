package client.control;

/**
 * Day 1 Contract view interface for the Assignment 2 Prototype equipment screen
 * ({@code LogisticsUI} in {@code client.boundary}).
 *
 * <p>Extends {@link InventoryView} from ClassDiagram.puml and adds the explicit prototype
 * feedback callbacks required by the assignment specification:
 * <ul>
 *   <li>Green confirmation feedback when an equipment update succeeds</li>
 *   <li>Clear Conflict Alert when the server rejects an update due to a Race Condition</li>
 *   <li>Live connection state feedback (host &amp; port)</li>
 * </ul>
 *
 * <p>Implementations in {@code client.boundary} must marshal all UI mutations onto the
 * JavaFX Application Thread ({@code Platform.runLater}).
 */
public interface EquipmentView extends InventoryView {

    /**
     * Displays a green confirmation message when the client's update succeeds.
     *
     * @param message confirmation text (e.g., "Equipment #101 updated successfully")
     */
    void showSuccessMessage(String message);

    /**
     * Displays a prominent Conflict Alert when the server rejects an update due to
     * an Optimistic Locking / Race Condition conflict.
     *
     * @param message explanation returned by the server
     */
    void showConflictAlert(String message);

    /**
     * Updates the connection status indicator in the client UI.
     *
     * @param connected  {@code true} when connected to the server, {@code false} when disconnected
     * @param serverInfo host:port string or disconnect reason
     */
    void showConnectionStatus(boolean connected, String serverInfo);
}
