package client.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.protocol.MessageAction;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import il.ac.braude.ocsfplus.protocol.ResponseStatus;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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
 *       thread; {@link InventoryView} implementations (such as {@code LogisticsUI}) marshal UI updates
 *       onto the JavaFX Application Thread via {@code Platform.runLater(...)} so this control stays free
 *       of JavaFX dependencies.</li>
 * </ul>
 *
 * <p>Owned by Partner 3. Turns {@code Equipment} entities into {@link EquipmentRowViewData}
 * so that {@code LogisticsUI} never imports {@code common.entity}.
 */
public class ResourceClientControl {

    public static final String CONFLICT_ALERT_TITLE = "Conflict";
    public static final String DISCONNECTED_ALERT_TITLE = "Connection Lost";
    private static final long DEFAULT_REQUEST_TIMEOUT_MILLIS = 10_000L;

    private final CrisisSyncClient client;
    private final long requestTimeoutMillis;
    private volatile InventoryView inventoryView;

    public ResourceClientControl(CrisisSyncClient client) {
        this(client, DEFAULT_REQUEST_TIMEOUT_MILLIS);
    }

    ResourceClientControl(CrisisSyncClient client, long requestTimeoutMillis) {
        this.client = Objects.requireNonNull(client, "client must not be null");
        if (requestTimeoutMillis <= 0) {
            throw new IllegalArgumentException("requestTimeoutMillis must be positive");
        }
        this.requestTimeoutMillis = requestTimeoutMillis;
        this.client.onPush(MessageAction.BROADCAST_UPDATE, this::handleResourcePushUpdate);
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
        client.sendRequest(MessageAction.GET_EQUIPMENT, null)
                .orTimeout(requestTimeoutMillis, TimeUnit.MILLISECONDS)
                .whenComplete(this::handleGetEquipmentCompletion);
    }

    /**
     * Requests an optimistic update of one equipment item (UPDATE_EQUIPMENT) via {@code CompletableFuture<MessageEnvelope>}.
     */
    public void updateEquipmentStatus(int equipmentId, EquipmentStatus status, int stationId, int expectedVersion) {
        Objects.requireNonNull(status, "status must not be null");
        Equipment updatePayload = Equipment.forUpdateRequest(equipmentId, status, stationId, expectedVersion);
        client.sendRequest(MessageAction.UPDATE_EQUIPMENT, updatePayload)
                .orTimeout(requestTimeoutMillis, TimeUnit.MILLISECONDS)
                .whenComplete((response, throwable) ->
                        handleUpdateEquipmentCompletion(updatePayload, response, throwable));
    }

    /**
     * Handles {@code BROADCAST_UPDATE} server pushes registered via {@code client.onPush(...)} on the OCSF reader thread.
     * Swallows runtime exceptions so a UI error can never terminate the OCSF client reader thread.
     */
    public void handleResourcePushUpdate(MessageEnvelope message) {
        try {
            InventoryView view = this.inventoryView;
            if (message == null || view == null) {
                return;
            }
            List<EquipmentRowViewData> rows = toRowViewData(message.getPayload());
            if (rows != null) {
                view.displayEquipmentTable(rows);
            }
        } catch (RuntimeException ex) {
            System.err.println("[CLIENT] Failed to handle BROADCAST_UPDATE push: " + ex.getMessage());
        }
    }

    /**
     * Notifies the active {@link InventoryView} that the server connection was lost.
     * Intended to be invoked by Partner 4's {@code client.setOnDisconnected(...)} callback in
     * {@code ClientLauncher}/{@code CrisisSyncClient} so this control never overwrites it.
     */
    public void handleServerDisconnected(String reason) {
        InventoryView view = this.inventoryView;
        if (view == null) {
            return;
        }
        String details = (reason != null && !reason.isBlank()) ? reason.trim() : "Server connection closed.";
        view.showAlert(DISCONNECTED_ALERT_TITLE, "Lost connection to server: " + details, true);
    }

    private void handleGetEquipmentCompletion(MessageEnvelope response, Throwable throwable) {
        InventoryView view = this.inventoryView;
        if (view == null) {
            return;
        }
        if (throwable != null) {
            Throwable cause = unwrap(throwable);
            view.showAlert(
                    "Connection Error",
                    "Failed to load equipment from server: " + describeThrowable(cause),
                    true);
            return;
        }
        if (response == null) {
            view.showAlert("Server Error", "Received an empty response from the server.", true);
            return;
        }
        if (!response.isOk()) {
            view.showAlert(
                    "Error",
                    resolveErrorMessage(response, "Failed to retrieve equipment list."),
                    true);
            return;
        }
        List<EquipmentRowViewData> rows = toRowViewData(response.getPayload());
        if (rows != null) {
            view.displayEquipmentTable(rows);
        }
    }

    private void handleUpdateEquipmentCompletion(
            Equipment requestedUpdate,
            MessageEnvelope response,
            Throwable throwable) {
        InventoryView view = this.inventoryView;
        if (view == null) {
            return;
        }
        if (throwable != null) {
            Throwable cause = unwrap(throwable);
            view.showAlert(
                    "Connection Error",
                    "Failed to send equipment update: " + describeThrowable(cause),
                    true);
            return;
        }
        if (response == null) {
            view.showAlert("Update Failed", "Received an empty response from the server.", true);
            return;
        }

        ResponseStatus status = response.getStatus();
        if (status == ResponseStatus.OK) {
            List<EquipmentRowViewData> rows = toRowViewData(response.getPayload());
            if (rows != null) {
                view.displayEquipmentTable(rows);
            }
            view.showAlert("Success", buildSuccessMessage(requestedUpdate, response.getPayload()), false);
            return;
        }

        if (status == ResponseStatus.CONFLICT) {
            // Note: MessageEnvelope.conflict carries payload == null; the server sends a unicast
            // BROADCAST_UPDATE push with the latest rows right before this reply.
            view.showAlert(
                    CONFLICT_ALERT_TITLE,
                    resolveErrorMessage(
                            response,
                            "Update conflict: another station modified this equipment first. The table has been updated with the latest state."),
                    true);
            return;
        }

        view.showAlert(
                "Update Failed",
                resolveErrorMessage(response, "Equipment update failed."),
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

    private static String buildSuccessMessage(Equipment requestedUpdate, Serializable payload) {
        Equipment updated = extractUpdatedEquipment(requestedUpdate, payload);
        if (updated != null) {
            return "Equipment #" + updated.getEquipmentId()
                    + " updated to " + updated.getStatus()
                    + " (Station " + updated.getCurrentStationId()
                    + ", v" + updated.getVersion() + ").";
        }
        if (requestedUpdate != null) {
            return "Equipment #" + requestedUpdate.getEquipmentId()
                    + " updated to " + requestedUpdate.getStatus()
                    + " (Station " + requestedUpdate.getCurrentStationId()
                    + ", v" + (requestedUpdate.getVersion() + 1) + ").";
        }
        return "Equipment updated successfully.";
    }

    private static Equipment extractUpdatedEquipment(Equipment requestedUpdate, Serializable payload) {
        if (payload instanceof Equipment eq) {
            return eq;
        }
        if (payload instanceof List<?> rawList && requestedUpdate != null) {
            for (Object item : rawList) {
                if (item instanceof Equipment eq && eq.getEquipmentId() == requestedUpdate.getEquipmentId()) {
                    return eq;
                }
            }
        }
        return null;
    }

    private static String resolveErrorMessage(MessageEnvelope message, String fallback) {
        String errorMessage = message.getErrorMessage();
        return (errorMessage != null && !errorMessage.isBlank()) ? errorMessage.trim() : fallback;
    }

    private static Throwable unwrap(Throwable throwable) {
        if (throwable instanceof CompletionException && throwable.getCause() != null) {
            return throwable.getCause();
        }
        return throwable;
    }

    private static String describeThrowable(Throwable throwable) {
        if (throwable instanceof TimeoutException) {
            return "Request timed out waiting for server response.";
        }
        String msg = throwable.getMessage();
        return (msg != null && !msg.isBlank()) ? msg : throwable.getClass().getSimpleName();
    }
}
