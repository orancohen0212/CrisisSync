package server.boundary;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import server.control.ClientConnectionViewData;
import server.control.ServerMonitorView;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * JavaFX server monitor screen: the connected-clients table and the live Concurrency &amp; Audit Log.
 * Matches ServerMonitorUI in ClassDiagram.puml ({@code ServerMonitorUI --|> ServerMonitorView}).
 *
 * <p>Threading: {@code CrisisSyncServer} calls this view from OCSF threads (the listener thread on connect and
 * one {@code ConnectionToClient} thread per station on requests and disconnects), possibly at the same moment.
 * Every method therefore copies its input on the calling thread and applies it on the JavaFX Application
 * Thread through {@link Platform#runLater(Runnable)}, which runs the updates one at a time in arrival order.
 *
 * <p>Layering rule (PackageDiagram.puml): depends only on {@code server.control} and {@code javafx}.
 * Owned by Partner 4.
 */
public class ServerMonitorUI implements ServerMonitorView {

    private static final DateTimeFormatter LOG_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final String CONNECTED_STYLE = "-fx-text-fill: #15803d; -fx-font-weight: bold;";
    private static final String DISCONNECTED_STYLE = "-fx-text-fill: #b91c1c; -fx-font-weight: bold;";

    /** Number of rows whose status is CONNECTED (read and written on the JavaFX Application Thread). */
    private int connectedClientsCount;

    private final ObservableList<ClientConnectionViewData> clientRows = FXCollections.observableArrayList();
    private final TableView<ClientConnectionViewData> clientsTable;
    private final Label clientsCountLabel;
    private final TextArea logArea;
    private final BorderPane root;

    public ServerMonitorUI() {
        Label titleLabel = new Label("CrisisSync Server Monitor");
        titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        clientsCountLabel = new Label();
        clientsCountLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #1e293b;");
        refreshCountLabel();

        clientsTable = buildClientsTable();
        VBox.setVgrow(clientsTable, Priority.ALWAYS);

        Label logLabel = new Label("Concurrency & Audit Log");
        logLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #1e293b;");

        logArea = new TextArea();
        logArea.setEditable(false);
        logArea.setWrapText(true);
        logArea.setStyle("-fx-font-family: 'Consolas', 'Monospaced'; -fx-font-size: 12px;");
        VBox.setVgrow(logArea, Priority.ALWAYS);

        Button clearLogButton = new Button("Clear Log");
        clearLogButton.setOnAction(event -> logArea.clear());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox logHeader = new HBox(10, logLabel, spacer, clearLogButton);

        VBox content = new VBox(10,
                titleLabel,
                clientsCountLabel,
                clientsTable,
                logHeader,
                logArea);
        content.setPadding(new Insets(16));

        root = new BorderPane(content);
        root.setStyle("-fx-background-color: #f8fafc;");
    }

    /**
     * Replaces the connected-clients table with the server's latest snapshot. Stations that left stay in the
     * snapshot with status DISCONNECTED, so the table shows the change immediately.
     *
     * @param rows current list of connected and disconnected client stations
     */
    @Override
    public void updateConnectedClientsTable(List<ClientConnectionViewData> rows) {
        // copy now: the caller may keep changing its own collection on the OCSF thread
        List<ClientConnectionViewData> snapshot = rows != null ? new ArrayList<>(rows) : List.of();
        runOnFxThread(() -> {
            clientRows.setAll(snapshot);
            int connected = 0;
            for (ClientConnectionViewData row : snapshot) {
                if (row != null && row.isConnected()) {
                    connected++;
                }
            }
            connectedClientsCount = connected;
            refreshCountLabel();
        });
    }

    /**
     * Appends one log line, prefixed with the time the server reported it.
     *
     * @param entry log line from the server (request, SELECT, UPDATE winner, conflict, connect/disconnect)
     */
    @Override
    public void appendConcurrencyLog(String entry) {
        // stamp on the calling thread, so the time is when the event happened, not when the screen caught up
        String line = "[" + LocalTime.now().format(LOG_TIME_FORMAT) + "] " + (entry != null ? entry : "") + "\n";
        runOnFxThread(() -> logArea.appendText(line));
    }

    /**
     * @return number of stations currently CONNECTED (call on the JavaFX Application Thread)
     */
    public int getConnectedClientsCount() {
        return connectedClientsCount;
    }

    /**
     * @return root node of the monitor screen, placed in a {@code Scene} by {@code ServerLauncher}
     */
    public Parent getRoot() {
        return root;
    }

    private TableView<ClientConnectionViewData> buildClientsTable() {
        TableView<ClientConnectionViewData> table = new TableView<>(clientRows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No client stations have connected yet."));
        table.setPrefHeight(220);

        TableColumn<ClientConnectionViewData, String> idColumn = new TableColumn<>("Client ID");
        idColumn.setCellValueFactory(new PropertyValueFactory<>("clientId"));

        TableColumn<ClientConnectionViewData, String> ipColumn = new TableColumn<>("IP Address");
        ipColumn.setCellValueFactory(new PropertyValueFactory<>("ipAddress"));

        TableColumn<ClientConnectionViewData, String> hostColumn = new TableColumn<>("Host Name");
        hostColumn.setCellValueFactory(new PropertyValueFactory<>("hostName"));

        TableColumn<ClientConnectionViewData, String> statusColumn = new TableColumn<>("Status");
        statusColumn.setCellValueFactory(new PropertyValueFactory<>("statusText"));
        statusColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(status);
                    setStyle("CONNECTED".equals(status) ? CONNECTED_STYLE : DISCONNECTED_STYLE);
                }
            }
        });

        table.getColumns().add(idColumn);
        table.getColumns().add(ipColumn);
        table.getColumns().add(hostColumn);
        table.getColumns().add(statusColumn);
        return table;
    }

    private void refreshCountLabel() {
        clientsCountLabel.setText("Connected clients: " + connectedClientsCount
                + "   (total stations this session: " + clientRows.size() + ")");
    }

    private static void runOnFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }
        try {
            Platform.runLater(action);
        } catch (IllegalStateException toolkitStopped) {
            // the window is already closed (server shutting down) - nothing left to update
        }
    }
}
