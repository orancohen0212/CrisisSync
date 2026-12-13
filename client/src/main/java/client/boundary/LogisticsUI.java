package client.boundary;

import client.control.EquipmentRowViewData;
import client.control.InventoryView;
import client.control.ResourceClientControl;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * JavaFX equipment inventory screen for the Assignment 2 distributed prototype.
 * Matches LogisticsUI in ClassDiagram.puml ({@code LogisticsUI --|> JavaFxView},
 * {@code LogisticsUI --|> InventoryView}, {@code LogisticsUI "1" -- "1" ResourceClientControl}).
 *
 * <p>Layering rule (PackageDiagram.puml): depends only on {@code client.control},
 * {@code common.enums}, and {@code javafx} — never on {@code common.entity},
 * {@code common.protocol}, {@code ocsfplus}, {@code ocsf}, or {@code server.*}.
 *
 * <p>Live synchronization: updates automatically when the server pushes
 * {@code BROADCAST_UPDATE} (including unicast refresh on {@code CONFLICT}) with no manual Refresh button.
 */
public class LogisticsUI extends JavaFxView implements InventoryView {

    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SYNC_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ResourceClientControl resourceClientControl;
    private int selectedEquipmentId = -1;
    private EquipmentRowViewData selectedRow;
    private boolean refreshingTable = false;
    private boolean updateInFlight = false;

    private final BorderPane root;
    private final ObservableList<EquipmentRowViewData> equipmentRows = FXCollections.observableArrayList();
    private final TableView<EquipmentRowViewData> equipmentTable;
    private final Label selectedItemLabel;
    private final ComboBox<EquipmentStatus> statusComboBox;
    private final TextField stationIdField;
    private final Button updateButton;
    private final Label feedbackLabel;
    private final Label liveSyncLabel;

    public LogisticsUI(ResourceClientControl resourceClientControl) {
        super("CrisisSync - Equipment Inventory");
        this.resourceClientControl = Objects.requireNonNull(
                resourceClientControl, "resourceClientControl must not be null");

        this.liveSyncLabel = new Label("Live Sync Active • Waiting for data...");
        this.liveSyncLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #0f766e; -fx-font-weight: bold;");

        Label headerTitle = new Label("CrisisSync — Equipment Inventory");
        headerTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        HBox topBar = new HBox(12, headerTitle, headerSpacer, liveSyncLabel);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(14, 18, 12, 18));
        topBar.setStyle("-fx-background-color: white; -fx-border-color: #e2e8f0; -fx-border-width: 0 0 1 0;");

        this.equipmentTable = buildEquipmentTable();

        this.selectedItemLabel = new Label("Select an equipment row to update");
        this.selectedItemLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #334155;");

        this.statusComboBox = new ComboBox<>(FXCollections.observableArrayList(EquipmentStatus.values()));
        this.statusComboBox.setPromptText("Status");
        this.statusComboBox.setPrefWidth(155);

        this.stationIdField = new TextField();
        this.stationIdField.setPromptText("Station ID");
        this.stationIdField.setPrefWidth(95);

        this.updateButton = new Button("Update Equipment");
        this.updateButton.setDisable(true);
        this.updateButton.setStyle(
                "-fx-background-color: #1d4ed8; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 7 14;");
        this.updateButton.setOnAction(event -> handleUpdateButtonClick());

        this.feedbackLabel = new Label();
        this.feedbackLabel.setWrapText(true);
        this.feedbackLabel.setMaxWidth(Double.MAX_VALUE);
        this.feedbackLabel.setVisible(false);
        this.feedbackLabel.setManaged(false);

        HBox controlsRow = new HBox(10,
                selectedItemLabel,
                new Region(),
                new Label("Status:"),
                statusComboBox,
                new Label("Station ID:"),
                stationIdField,
                updateButton);
        HBox.setHgrow(controlsRow.getChildren().get(1), Priority.ALWAYS);
        controlsRow.setAlignment(Pos.CENTER_LEFT);

        VBox bottomPanel = new VBox(10, controlsRow, feedbackLabel);
        bottomPanel.setPadding(new Insets(12, 18, 14, 18));
        bottomPanel.setStyle("-fx-background-color: white; -fx-border-color: #e2e8f0; -fx-border-width: 1 0 0 0;");

        this.root = new BorderPane();
        this.root.setTop(topBar);
        this.root.setCenter(equipmentTable);
        this.root.setBottom(bottomPanel);
        this.root.setStyle("-fx-background-color: #f8fafc;");
        BorderPane.setMargin(equipmentTable, new Insets(12, 18, 12, 18));

        this.equipmentTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, previous, current) -> {
                    if (!refreshingTable) {
                        updateSelectedRow(current, true);
                    }
                });
    }

    /**
     * Validates the station ID input before sending an update request.
     *
     * @param text raw text from the station ID field
     * @return {@code null} if valid, or a user-facing validation error message
     */
    public static String validateStationId(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "Please enter a valid Station ID (positive integer).";
        }
        try {
            int stationId = Integer.parseInt(text.trim());
            if (stationId <= 0) {
                return "Station ID must be a positive integer.";
            }
            return null;
        } catch (NumberFormatException e) {
            return "Station ID must be a valid positive integer.";
        }
    }

    /**
     * Merges incoming table rows with currently displayed rows while preventing stale
     * out-of-order snapshots from rolling back any equipment row to a lower {@code version}.
     */
    public static List<EquipmentRowViewData> mergeMonotonicRows(
            List<EquipmentRowViewData> currentRows,
            List<EquipmentRowViewData> incomingRows) {
        if (incomingRows == null || incomingRows.isEmpty()) {
            return List.of();
        }
        if (currentRows == null || currentRows.isEmpty()) {
            return new ArrayList<>(incomingRows);
        }
        Map<Integer, EquipmentRowViewData> existingById = new HashMap<>(currentRows.size());
        for (EquipmentRowViewData row : currentRows) {
            existingById.put(row.getEquipmentId(), row);
        }
        List<EquipmentRowViewData> merged = new ArrayList<>(incomingRows.size());
        for (EquipmentRowViewData incoming : incomingRows) {
            EquipmentRowViewData existing = existingById.get(incoming.getEquipmentId());
            if (existing != null && incoming.getVersion() < existing.getVersion()) {
                merged.add(existing);
            } else {
                merged.add(incoming);
            }
        }
        return merged;
    }

    @Override
    public void displayEquipmentTable(List<EquipmentRowViewData> rows) {
        runOnFxThread(() -> {
            int previouslySelectedId = selectedEquipmentId;
            refreshingTable = true;
            try {
                equipmentRows.setAll(mergeMonotonicRows(equipmentRows, rows));
                liveSyncLabel.setText("Live Sync Active • Last updated " + LocalTime.now().format(SYNC_TIME_FORMAT));
                liveSyncLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #0f766e; -fx-font-weight: bold;");

                if (previouslySelectedId > 0) {
                    EquipmentRowViewData matchingRow = null;
                    for (EquipmentRowViewData row : equipmentRows) {
                        if (row.getEquipmentId() == previouslySelectedId) {
                            matchingRow = row;
                            break;
                        }
                    }
                    if (matchingRow != null) {
                        equipmentTable.getSelectionModel().select(matchingRow);
                        updateSelectedRow(matchingRow, false);
                    } else {
                        equipmentTable.getSelectionModel().clearSelection();
                        updateSelectedRow(null, true);
                    }
                }
            } finally {
                refreshingTable = false;
            }
        });
    }

    /**
     * Delegates an equipment status/station update to {@link ResourceClientControl}.
     * Signature matches {@code LogisticsUI.onUpdateEquipmentStatusClicked} in ClassDiagram.puml.
     */
    public void onUpdateEquipmentStatusClicked(
            int equipmentId,
            EquipmentStatus status,
            int stationId,
            int expectedVersion) {
        resourceClientControl.updateEquipmentStatus(equipmentId, status, stationId, expectedVersion);
    }

    @Override
    public void showAlert(String title, String message, boolean isError) {
        runOnFxThread(() -> {
            updateInFlight = false;
            updateButton.setDisable(selectedRow == null);

            String text = message != null ? message : "";
            if (!isError) {
                showInlineFeedback(text, false);
                return;
            }
            if (ResourceClientControl.DISCONNECTED_ALERT_TITLE.equalsIgnoreCase(title)) {
                liveSyncLabel.setText("Disconnected from server");
                liveSyncLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #b91c1c; -fx-font-weight: bold;");
            }
            if (ResourceClientControl.CONFLICT_ALERT_TITLE.equalsIgnoreCase(title)) {
                showInlineFeedback("Conflict: " + text, true);
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle(ResourceClientControl.CONFLICT_ALERT_TITLE);
                alert.setHeaderText("Race Condition Conflict");
                alert.setContentText(text);
                alert.show();
                return;
            }
            showInlineFeedback(text, true);
            super.showAlert(title, text, true);
        });
    }

    @Override
    public void refreshView() {
        runOnFxThread(equipmentTable::refresh);
    }

    public Parent getRoot() {
        return root;
    }

    public void showOnStage(Stage stage) {
        Objects.requireNonNull(stage, "stage must not be null");
        // Reset previous session rows/state so a fresh connection (even after a DB reset to v1)
        // accepts the server's initial GET_EQUIPMENT snapshot without stale-version filtering.
        equipmentRows.clear();
        equipmentTable.getSelectionModel().clearSelection();
        updateSelectedRow(null, true);
        updateInFlight = false;

        stage.setTitle(getStageTitle());
        Scene scene = root.getScene() != null ? root.getScene() : new Scene(root, 920, 560);
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();
    }

    private TableView<EquipmentRowViewData> buildEquipmentTable() {
        TableView<EquipmentRowViewData> table = new TableView<>(equipmentRows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No equipment data received yet."));

        TableColumn<EquipmentRowViewData, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getEquipmentId()));
        idCol.setMaxWidth(90);

        TableColumn<EquipmentRowViewData, EquipmentType> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getEquipmentType()));

        TableColumn<EquipmentRowViewData, EquipmentStatus> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getStatus()));
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(EquipmentStatus item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item.toString());
                    setStyle(switch (item) {
                        case AVAILABLE -> "-fx-text-fill: #15803d; -fx-font-weight: bold;";
                        case RESERVED -> "-fx-text-fill: #b45309; -fx-font-weight: bold;";
                        case OUT_OF_SERVICE -> "-fx-text-fill: #b91c1c; -fx-font-weight: bold;";
                    });
                }
            }
        });

        TableColumn<EquipmentRowViewData, Integer> stationCol = new TableColumn<>("Station ID");
        stationCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getStationId()));
        stationCol.setMaxWidth(110);

        TableColumn<EquipmentRowViewData, Integer> engineHoursCol = new TableColumn<>("Engine Hours");
        engineHoursCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getEngineHours()));
        engineHoursCol.setMaxWidth(120);

        TableColumn<EquipmentRowViewData, String> updatedCol = new TableColumn<>("Last Status Update");
        updatedCol.setCellValueFactory(cell -> {
            LocalDateTime updated = cell.getValue().getLastStatusUpdate();
            return new ReadOnlyStringWrapper(updated != null ? updated.format(TIMESTAMP_FORMAT) : "-");
        });

        TableColumn<EquipmentRowViewData, Integer> versionCol = new TableColumn<>("Version");
        versionCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getVersion()));
        versionCol.setMaxWidth(90);

        table.getColumns().addAll(
                List.of(idCol, typeCol, statusCol, stationCol, engineHoursCol, updatedCol, versionCol));
        return table;
    }

    private void updateSelectedRow(EquipmentRowViewData row, boolean syncFormInputs) {
        if (row == null) {
            this.selectedRow = null;
            this.selectedEquipmentId = -1;
            this.selectedItemLabel.setText("Select an equipment row to update");
            this.updateButton.setDisable(true);
            return;
        }
        this.selectedRow = row;
        this.selectedEquipmentId = row.getEquipmentId();
        this.selectedItemLabel.setText(
                "Selected: #" + row.getEquipmentId() + " (" + row.getEquipmentType() + ", v" + row.getVersion() + ")");
        if (syncFormInputs) {
            this.statusComboBox.setValue(row.getStatus());
            this.stationIdField.setText(String.valueOf(row.getStationId()));
        }
        this.updateButton.setDisable(updateInFlight);
    }

    private void handleUpdateButtonClick() {
        if (updateInFlight) {
            return;
        }
        if (selectedRow == null) {
            showInlineFeedback("Please select an equipment row first.", true);
            return;
        }
        EquipmentStatus selectedStatus = statusComboBox.getValue();
        if (selectedStatus == null) {
            showInlineFeedback("Please select a target status.", true);
            return;
        }
        String stationValidationError = validateStationId(stationIdField.getText());
        if (stationValidationError != null) {
            showInlineFeedback(stationValidationError, true);
            return;
        }

        int stationId = Integer.parseInt(stationIdField.getText().trim());
        updateInFlight = true;
        updateButton.setDisable(true);
        onUpdateEquipmentStatusClicked(
                selectedRow.getEquipmentId(),
                selectedStatus,
                stationId,
                selectedRow.getVersion());
    }

    private void showInlineFeedback(String message, boolean isError) {
        feedbackLabel.setText(message);
        if (isError) {
            feedbackLabel.setStyle(
                    "-fx-background-color: #fee2e2; -fx-text-fill: #991b1b; "
                            + "-fx-border-color: #fca5a5; -fx-border-radius: 4; -fx-background-radius: 4; "
                            + "-fx-padding: 8 12; -fx-font-weight: bold;");
        } else {
            feedbackLabel.setStyle(
                    "-fx-background-color: #dcfce7; -fx-text-fill: #166534; "
                            + "-fx-border-color: #86efac; -fx-border-radius: 4; -fx-background-radius: 4; "
                            + "-fx-padding: 8 12; -fx-font-weight: bold;");
        }
        feedbackLabel.setVisible(true);
        feedbackLabel.setManaged(true);
    }

    private static void runOnFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}
