package client.boundary;

import client.control.CrisisSyncClient;
import client.control.ResourceClientControl;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

/**
 * Entry point of the CrisisSync client station ({@code G01_Prototype_Client.jar}).
 *
 * <p>Wires the client side together, one object of each kind for the whole run:
 * <pre>
 *   CrisisSyncClient (OCSF+)  &lt;--  ResourceClientControl  &lt;--  LogisticsUI (InventoryView)
 *          ^
 *       LoginUI (server IP + port, never hardcoded)
 * </pre>
 * Flow: {@link LoginUI} opens the connection, then {@link LogisticsUI} is shown and
 * {@code GET_EQUIPMENT} is requested. Live {@code BROADCAST_UPDATE} pushes are handled by
 * {@link ResourceClientControl}, which registers its own {@code onPush} listener.
 *
 * <p>Disconnect handling: {@code EnhancedClient} keeps a single {@code setOnDisconnected} callback, so it is
 * registered only here. When the server goes away the station returns to {@link LoginUI} with an error banner,
 * so the user can reconnect (the same {@link CrisisSyncClient} and {@link ResourceClientControl} are reused,
 * so push listeners are never registered twice).
 *
 * <p>Layering rule (PackageDiagram.puml): depends only on {@code client.control} and {@code javafx}.
 * Owned by Partner 4.
 */
public class ClientLauncher extends Application {

    private CrisisSyncClient client;
    private volatile boolean shuttingDown;

    /**
     * Builds the client objects and shows the connection screen.
     */
    @Override
    public void start(Stage primaryStage) {
        client = new CrisisSyncClient();
        ResourceClientControl resourceClientControl = new ResourceClientControl(client);

        LogisticsUI logisticsUI = new LogisticsUI(resourceClientControl);
        resourceClientControl.setInventoryView(logisticsUI);

        LoginUI loginUI = new LoginUI(client, () -> {
            // runs on the JavaFX Application Thread after a successful connectToServer(...)
            logisticsUI.showOnStage(primaryStage);
            primaryStage.setTitle(logisticsUI.getStageTitle() + " - " + client.getHost() + ":" + client.getPort());
            resourceClientControl.fetchAllEquipment();
        });

        // Called on the OCSF reader thread (or the thread that called disconnect()).
        client.setOnDisconnected(reason -> {
            if (shuttingDown) {
                return; // the user closed the window - nothing to show
            }
            Platform.runLater(() -> {
                loginUI.showOnStage(primaryStage);
                loginUI.displayAuthError("Disconnected from server: " + reason
                        + ". Check the server and connect again.");
            });
        });

        primaryStage.setMinWidth(480);
        primaryStage.setMinHeight(340);
        loginUI.showOnStage(primaryStage);
    }

    /**
     * Called by JavaFX when the last window is closed: closes the socket cleanly, so the server
     * immediately marks this station as DISCONNECTED.
     */
    @Override
    public void stop() {
        shuttingDown = true;
        if (client != null) {
            client.disconnect();
        }
    }

    /**
     * Main method of the client JAR (Main-Class in the manifest).
     *
     * @param args not used - the server address is entered in {@link LoginUI}
     */
    public static void main(String[] args) {
        launch(args);
    }
}
