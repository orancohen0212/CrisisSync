package client.control;

import common.enums.EquipmentStatus;
import common.protocol.ProtocolMessage;

import java.util.Objects;

/**
 * Client control for the equipment screen (Assignment 2 prototype subset).
 * Matches ResourceClientControl in ClassDiagram.puml
 * ({@code ResourceClientControl "1" -- "1" CrisisSyncClient : communicates via},
 * {@code ResourceClientControl "1" -- "0..1" InventoryView : updates}).
 *
 * <p>Owned by Partner 3. Turns {@code Equipment} entities into {@link EquipmentRowViewData}
 * so that {@code LogisticsUI} never imports {@code common.entity}.
 *
 * <p>SKELETON: the signatures are final, the bodies are still to be written.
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
        // TODO Partner 3: client.sendRequest(ProtocolMessage.request(MessageAction.GET_EQUIPMENT, null, 0));
        throw new UnsupportedOperationException("ResourceClientControl.fetchAllEquipment - not implemented yet");
    }

    /**
     * Requests an optimistic update of one equipment item (UPDATE_EQUIPMENT).
     */
    public void updateEquipmentStatus(int equipmentId, EquipmentStatus status, int stationId, int expectedVersion) {
        // TODO Partner 3: send Equipment.forUpdateRequest(equipmentId, status, stationId, expectedVersion)
        throw new UnsupportedOperationException("ResourceClientControl.updateEquipmentStatus - not implemented yet");
    }

    /**
     * Handles every message from the server (called by CrisisSyncClient on the OCSF thread).
     * GET_EQUIPMENT / BROADCAST_UPDATE -> inventoryView.displayEquipmentTable(rows);
     * UPDATE_EQUIPMENT success -> showAlert("Success", ..., false);
     * CONFLICT_ERROR -> showAlert("Conflict", ..., true) and display the latest rows.
     */
    public void handleResourcePushUpdate(ProtocolMessage message) {
        // TODO Partner 3
        throw new UnsupportedOperationException("ResourceClientControl.handleResourcePushUpdate - not implemented yet");
    }
}
