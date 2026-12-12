package client.control;

import common.enums.EquipmentStatus;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;

import java.util.Objects;

/**
 * Client control for the equipment screen (Assignment 2 prototype subset).
 * Matches ResourceClientControl in ClassDiagram.puml
 * ({@code ResourceClientControl "1" -- "1" CrisisSyncClient : communicates via},
 * {@code ResourceClientControl "1" -- "0..1" InventoryView : updates}).
 *
 * <p>OCSF+ communication flow:
 * <ul>
 *   <li>The constructor is the sole owner of push registration: it registers
 *       {@code client.onPush(MessageAction.BROADCAST_UPDATE, this::handleResourcePushUpdate)}
 *       so {@code CrisisSyncClient} does not duplicate registration.</li>
 *   <li>{@link #fetchAllEquipment()} and {@link #updateEquipmentStatus} invoke
 *       {@code client.sendRequest(...)} and handle the returned {@code CompletableFuture<MessageEnvelope>}
 *       ({@code OK}, {@code CONFLICT}, {@code ERROR}, or {@code IOException} when disconnected, without
 *       checking {@code isConnected()} manually).</li>
 *   <li>On {@code CONFLICT}, {@code MessageEnvelope.conflict(...)} carries {@code payload == null}; the server
 *       sends a unicast {@code BROADCAST_UPDATE} push with the latest rows to the losing client right
 *       before the {@code CONFLICT} reply so the table refreshes before the Conflict Alert is shown.</li>
 *   <li>Both {@code CompletableFuture} callbacks and {@code onPush} listeners execute on the OCSF reader
 *       thread, so every {@code InventoryView} UI update passes through {@code javafx.application.Platform.runLater(...)}.</li>
 * </ul>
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
        // TODO Partner 3 (in implementation): client.onPush(MessageAction.BROADCAST_UPDATE, this::handleResourcePushUpdate);
    }

    /**
     * Registers the screen that shows the equipment table (LogisticsUI).
     */
    public void setInventoryView(InventoryView inventoryView) {
        this.inventoryView = inventoryView;
    }

    /**
     * Requests all equipment rows from the server (GET_EQUIPMENT) via {@code CompletableFuture<MessageEnvelope>}.
     */
    public void fetchAllEquipment() {
        // TODO Partner 3: client.sendRequest(MessageAction.GET_EQUIPMENT, null).whenComplete(...)
        throw new UnsupportedOperationException("ResourceClientControl.fetchAllEquipment - not implemented yet");
    }

    /**
     * Requests an optimistic update of one equipment item (UPDATE_EQUIPMENT) via {@code CompletableFuture<MessageEnvelope>}.
     */
    public void updateEquipmentStatus(int equipmentId, EquipmentStatus status, int stationId, int expectedVersion) {
        // TODO Partner 3: client.sendRequest(MessageAction.UPDATE_EQUIPMENT,
        //         Equipment.forUpdateRequest(equipmentId, status, stationId, expectedVersion)).whenComplete(...)
        throw new UnsupportedOperationException("ResourceClientControl.updateEquipmentStatus - not implemented yet");
    }

    /**
     * Handles {@code BROADCAST_UPDATE} server pushes registered via {@code client.onPush(...)} on the OCSF reader thread.
     */
    public void handleResourcePushUpdate(MessageEnvelope message) {
        // TODO Partner 3: convert Equipment list to EquipmentRowViewData and display on inventoryView
        throw new UnsupportedOperationException("ResourceClientControl.handleResourcePushUpdate - not implemented yet");
    }
}
