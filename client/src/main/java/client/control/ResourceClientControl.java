package client.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.protocol.MessageAction;
import common.protocol.ProtocolMessage;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Client control for the equipment screen (Assignment 2 prototype subset).
 * Matches ResourceClientControl in ClassDiagram.puml
 * ({@code ResourceClientControl "1" -- "1" CrisisSyncClient : communicates via},
 * {@code ResourceClientControl "1" -- "0..1" InventoryView : updates}).
 *
 * <p>Owned by Partner 3. Turns {@code Equipment} entities into {@link EquipmentRowViewData}
 * so that {@code LogisticsUI} never imports {@code common.entity}.
 */
public class ResourceClientControl {

    private final CrisisSyncClient client;
    private InventoryView inventoryView;

    public ResourceClientControl(CrisisSyncClient client) {
        this.client = Objects.requireNonNull(client, "client must not be null");
    }

    /**
     * Registers the screen that shows the equipment table (LogisticsUI).
     */
    public void setInventoryView(InventoryView inventoryView) {
        this.inventoryView = inventoryView;
    }

    /**
     * Requests all equipment rows from the server (GET_EQUIPMENT).
     */
    public void fetchAllEquipment() {
        try {
            client.sendRequest(ProtocolMessage.request(MessageAction.GET_EQUIPMENT, null, 0));
        } catch (IOException e) {
            if (inventoryView != null) {
                inventoryView.showAlert(
                        "Connection Error",
                        "Failed to load equipment from server: " + e.getMessage(),
                        true);
            }
        }
    }

    /**
     * Requests an optimistic update of one equipment item (UPDATE_EQUIPMENT).
     */
    public void updateEquipmentStatus(int equipmentId, EquipmentStatus status, int stationId, int expectedVersion) {
        Objects.requireNonNull(status, "status must not be null");
        Equipment updatePayload = Equipment.forUpdateRequest(equipmentId, status, stationId, expectedVersion);
        try {
            client.sendRequest(ProtocolMessage.request(MessageAction.UPDATE_EQUIPMENT, updatePayload, 0));
        } catch (IOException e) {
            if (inventoryView != null) {
                inventoryView.showAlert(
                        "Connection Error",
                        "Failed to send equipment update: " + e.getMessage(),
                        true);
            }
        }
    }

    /**
     * Handles every message from the server (called by CrisisSyncClient on the OCSF thread).
     * GET_EQUIPMENT / BROADCAST_UPDATE -> inventoryView.displayEquipmentTable(rows);
     * UPDATE_EQUIPMENT success -> showAlert("Success", ..., false);
     * CONFLICT_ERROR -> display the latest rows and showAlert("Conflict", ..., true).
     */
    public void handleResourcePushUpdate(ProtocolMessage message) {
        if (message == null || inventoryView == null) {
            return;
        }
        MessageAction action = message.getAction();
        if (action == null) {
            if (!message.isSuccess()) {
                inventoryView.showAlert(
                        "Server Error",
                        resolveErrorMessage(message, "Received an invalid server response."),
                        true);
            }
            return;
        }

        switch (action) {
            case GET_EQUIPMENT -> handleGetEquipmentResponse(message);
            case BROADCAST_UPDATE -> handleBroadcastUpdate(message);
            case UPDATE_EQUIPMENT -> handleUpdateEquipmentResponse(message);
            case CONFLICT_ERROR -> handleConflictError(message);
            default -> {
                if (!message.isSuccess()) {
                    inventoryView.showAlert(
                            "Server Error",
                            resolveErrorMessage(message, "Unexpected server error."),
                            true);
                }
            }
        }
    }

    private void handleGetEquipmentResponse(ProtocolMessage message) {
        if (!message.isSuccess()) {
            inventoryView.showAlert(
                    "Error",
                    resolveErrorMessage(message, "Failed to retrieve equipment list."),
                    true);
            return;
        }
        List<EquipmentRowViewData> rows = toRowViewData(message.getPayload());
        if (rows != null) {
            inventoryView.displayEquipmentTable(rows);
        }
    }

    private void handleBroadcastUpdate(ProtocolMessage message) {
        List<EquipmentRowViewData> rows = toRowViewData(message.getPayload());
        if (rows != null) {
            inventoryView.displayEquipmentTable(rows);
        }
    }

    private void handleUpdateEquipmentResponse(ProtocolMessage message) {
        if (!message.isSuccess()) {
            inventoryView.showAlert(
                    "Update Failed",
                    resolveErrorMessage(message, "Equipment update failed."),
                    true);
            return;
        }
        List<EquipmentRowViewData> rows = toRowViewData(message.getPayload());
        if (rows != null) {
            inventoryView.displayEquipmentTable(rows);
        }
        inventoryView.showAlert("Success", buildSuccessMessage(message.getPayload()), false);
    }

    private void handleConflictError(ProtocolMessage message) {
        List<EquipmentRowViewData> latestRows = toRowViewData(message.getPayload());
        if (latestRows != null) {
            inventoryView.displayEquipmentTable(latestRows);
        }
        inventoryView.showAlert(
                "Conflict",
                resolveErrorMessage(
                        message,
                        "Update conflict: another station modified this equipment first. The table has been updated with the latest state."),
                true);
    }

    private static List<EquipmentRowViewData> toRowViewData(Serializable payload) {
        if (!(payload instanceof List<?> rawList)) {
            return null;
        }
        List<EquipmentRowViewData> rows = new ArrayList<>(rawList.size());
        for (Object item : rawList) {
            if (item instanceof Equipment equipment) {
                rows.add(EquipmentRowViewData.fromEntity(equipment));
            }
        }
        return Collections.unmodifiableList(rows);
    }

    private static String buildSuccessMessage(Serializable payload) {
        if (payload instanceof Equipment eq) {
            return "Equipment #" + eq.getEquipmentId()
                    + " updated to " + eq.getStatus()
                    + " (Station " + eq.getCurrentStationId()
                    + ", v" + eq.getVersion() + ").";
        }
        return "Equipment updated successfully.";
    }

    private static String resolveErrorMessage(ProtocolMessage message, String fallback) {
        String errorMessage = message.getErrorMessage();
        return (errorMessage != null && !errorMessage.isBlank()) ? errorMessage.trim() : fallback;
    }
}
