package client.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import common.protocol.MessageAction;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit and integration-style tests for {@link ResourceClientControl} using {@link FakeCrisisSyncClient}
 * over the OCSF+ {@link MessageEnvelope} / {@code CompletableFuture} / {@code onPush} contract.
 */
class ResourceClientControlTest {

    @Test
    void fetchAllEquipmentSendsGetEquipmentRequest() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        control.fetchAllEquipment();

        MessageEnvelope sent = fakeClient.getLastSentMessage();
        assertNotNull(sent);
        assertTrue(sent.isAction(MessageAction.GET_EQUIPMENT));
        assertNotNull(sent.getCorrelationId());
        assertNull(sent.getPayload());
    }

    @Test
    void getEquipmentResponseMapsEntitiesToRowViewData() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        control.fetchAllEquipment();
        MessageEnvelope sent = fakeClient.getLastSentMessage();

        LocalDateTime now = LocalDateTime.of(2026, 12, 8, 10, 15, 0);
        ArrayList<Equipment> serverRows = new ArrayList<>();
        serverRows.add(new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.AVAILABLE, 1, 420, now, 1));
        serverRows.add(new Equipment(102, EquipmentType.FIRE_TRUCK, EquipmentStatus.RESERVED, 2, 890, now, 3));

        fakeClient.simulateServerMessage(MessageEnvelope.ok(sent, serverRows));

        assertEquals(1, view.tableSnapshots.size());
        List<EquipmentRowViewData> displayed = view.lastRows();
        assertEquals(2, displayed.size());
        assertEquals(101, displayed.get(0).getEquipmentId());
        assertEquals(EquipmentType.AMBULANCE, displayed.get(0).getEquipmentType());
        assertEquals(EquipmentStatus.AVAILABLE, displayed.get(0).getStatus());
        assertEquals(1, displayed.get(0).getStationId());
        assertEquals(420, displayed.get(0).getEngineHours());
        assertEquals(now, displayed.get(0).getLastStatusUpdate());
        assertEquals(1, displayed.get(0).getVersion());
    }

    @Test
    void updateEquipmentStatusSendsOptimisticUpdatePayload() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);

        control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 4, 2);

        MessageEnvelope sent = fakeClient.getLastSentMessage();
        assertNotNull(sent);
        assertTrue(sent.isAction(MessageAction.UPDATE_EQUIPMENT));
        assertInstanceOf(Equipment.class, sent.getPayload());

        Equipment payload = sent.payloadAs(Equipment.class);
        assertEquals(101, payload.getEquipmentId());
        assertEquals(EquipmentStatus.RESERVED, payload.getStatus());
        assertEquals(4, payload.getCurrentStationId());
        assertEquals(2, payload.getVersion());
    }

    @Test
    void updateSuccessShowsNonErrorSuccessAlert() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 3, 1);
        MessageEnvelope sent = fakeClient.getLastSentMessage();

        Equipment updated = new Equipment(
                101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 3, 420, LocalDateTime.now(), 2);
        fakeClient.simulateServerMessage(MessageEnvelope.ok(sent, updated));

        assertEquals(1, view.alerts.size());
        RecordedAlert alert = view.alerts.get(0);
        assertEquals("Success", alert.title());
        assertFalse(alert.isError());
        assertTrue(alert.message().contains("#101"));
    }

    @Test
    void updateSuccessWithEquipmentListPayloadShowsDetailedSuccessAlert() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 3, 1);
        MessageEnvelope sent = fakeClient.getLastSentMessage();

        ArrayList<Equipment> latestTable = new ArrayList<>();
        latestTable.add(new Equipment(
                101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 3, 420, LocalDateTime.now(), 2));
        latestTable.add(new Equipment(
                102, EquipmentType.FIRE_TRUCK, EquipmentStatus.AVAILABLE, 1, 890, LocalDateTime.now(), 1));
        fakeClient.simulateServerMessage(MessageEnvelope.ok(sent, latestTable));

        assertEquals(1, view.tableSnapshots.size());
        assertEquals(2, view.lastRows().size());
        assertEquals(1, view.alerts.size());
        RecordedAlert alert = view.alerts.get(0);
        assertEquals("Success", alert.title());
        assertFalse(alert.isError());
        assertTrue(alert.message().contains("#101"));
        assertTrue(alert.message().contains("Station 3"));
        assertTrue(alert.message().contains("v2"));
    }

    @Test
    void broadcastUpdatePushAutomaticallyUpdatesTableViaOnPush() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        ArrayList<Equipment> pushed = new ArrayList<>();
        pushed.add(new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 2, 420, LocalDateTime.now(), 2));

        fakeClient.simulateServerMessage(MessageEnvelope.push(MessageAction.BROADCAST_UPDATE, pushed));

        assertEquals(1, view.tableSnapshots.size());
        assertEquals(EquipmentStatus.RESERVED, view.lastRows().get(0).getStatus());
        assertEquals(2, view.lastRows().get(0).getStationId());
        assertEquals(2, view.lastRows().get(0).getVersion());
        assertTrue(view.alerts.isEmpty());
    }

    @Test
    void conflictReplyWithUnicastPushRefreshesTableAndShowsConflictAlert() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 3, 1);
        MessageEnvelope sent = fakeClient.getLastSentMessage();

        ArrayList<Equipment> latestRows = new ArrayList<>();
        latestRows.add(new Equipment(
                101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 2, 420, LocalDateTime.now(), 2));

        // Server sends unicast BROADCAST_UPDATE push before CONFLICT reply (which has payload == null).
        fakeClient.simulateServerMessage(MessageEnvelope.push(MessageAction.BROADCAST_UPDATE, latestRows));
        fakeClient.simulateServerMessage(
                MessageEnvelope.conflict(sent, "Equipment #101 already reserved by station 2"));

        assertEquals(1, view.tableSnapshots.size());
        assertEquals(2, view.lastRows().get(0).getVersion());
        assertEquals(1, view.alerts.size());
        RecordedAlert alert = view.alerts.get(0);
        assertEquals("Conflict", alert.title());
        assertTrue(alert.isError());
        assertTrue(alert.message().contains("101"));
    }

    @Test
    void errorResponseShowsErrorAlert() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        control.fetchAllEquipment();
        fakeClient.simulateServerMessage(MessageEnvelope.error(fakeClient.getLastSentMessage(), "DB unavailable"));

        control.updateEquipmentStatus(999, EquipmentStatus.RESERVED, 2, 1);
        fakeClient.simulateServerMessage(MessageEnvelope.notFound(fakeClient.getLastSentMessage(), "Equipment #999 not found"));

        assertEquals(2, view.alerts.size());
        assertEquals("Error", view.alerts.get(0).title());
        assertTrue(view.alerts.get(0).isError());
        assertTrue(view.alerts.get(0).message().contains("DB unavailable"));

        assertEquals("Update Failed", view.alerts.get(1).title());
        assertTrue(view.alerts.get(1).isError());
        assertTrue(view.alerts.get(1).message().contains("999"));
    }

    @Test
    void sendFailureReportsConnectionErrorAlertInsteadOfThrowing() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        fakeClient.setSendFailure(new IOException("Socket closed"));
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        assertDoesNotThrow(control::fetchAllEquipment);
        assertDoesNotThrow(() -> control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 2, 1));

        assertEquals(2, view.alerts.size());
        assertEquals("Connection Error", view.alerts.get(0).title());
        assertTrue(view.alerts.get(0).isError());
        assertEquals("Connection Error", view.alerts.get(1).title());
        assertTrue(view.alerts.get(1).isError());
    }

    @Test
    void twoClientRaceConditionSimulationProducesOneWinnerAndOneConflictAndSyncsBothViews() {
        FakeCrisisSyncClient.InMemoryEquipmentStore store = new FakeCrisisSyncClient.InMemoryEquipmentStore();

        FakeCrisisSyncClient clientA = new FakeCrisisSyncClient(store);
        ResourceClientControl controlA = new ResourceClientControl(clientA);
        RecordingInventoryView viewA = new RecordingInventoryView();
        controlA.setInventoryView(viewA);

        FakeCrisisSyncClient clientB = new FakeCrisisSyncClient(store);
        ResourceClientControl controlB = new ResourceClientControl(clientB);
        RecordingInventoryView viewB = new RecordingInventoryView();
        controlB.setInventoryView(viewB);

        // Both stations load the initial table (item #101 is Available, v1)
        controlA.fetchAllEquipment();
        controlB.fetchAllEquipment();
        assertEquals(1, viewA.lastRows().get(0).getVersion());
        assertEquals(1, viewB.lastRows().get(0).getVersion());

        // Station A reserves #101 for station 2 using expectedVersion = 1 -> wins
        controlA.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 2, 1);

        // Station B still attempts to reserve #101 for station 3 with stale expectedVersion = 1 -> conflict
        controlB.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 3, 1);

        assertEquals(1, viewA.alerts.size());
        assertEquals("Success", viewA.alerts.get(0).title());
        assertFalse(viewA.alerts.get(0).isError());

        assertEquals(1, viewB.alerts.size());
        assertEquals("Conflict", viewB.alerts.get(0).title());
        assertTrue(viewB.alerts.get(0).isError());

        // Both clients now display the exact same DB state (Reserved at station 2, version 2)
        EquipmentRowViewData rowA = viewA.lastRows().get(0);
        EquipmentRowViewData rowB = viewB.lastRows().get(0);
        assertEquals(rowA, rowB);
        assertEquals(EquipmentStatus.RESERVED, rowA.getStatus());
        assertEquals(2, rowA.getStationId());
        assertEquals(2, rowA.getVersion());
    }

    @Test
    void serverDisconnectShowsConnectionLostAlert() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);
        fakeClient.setOnDisconnected(control::handleServerDisconnected);

        fakeClient.simulateDisconnect("Server shut down");

        assertEquals(1, view.alerts.size());
        RecordedAlert alert = view.alerts.get(0);
        assertEquals(ResourceClientControl.DISCONNECTED_ALERT_TITLE, alert.title());
        assertTrue(alert.isError());
    }

    @Test
    void requestTimeoutShowsConnectionErrorAlert() throws InterruptedException {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient, 50L);
        CountDownLatch alertLatch = new CountDownLatch(1);
        List<RecordedAlert> alerts = new ArrayList<>();
        control.setInventoryView(new InventoryView() {
            @Override
            public void refreshView() {
            }

            @Override
            public void showAlert(String title, String message, boolean isError) {
                alerts.add(new RecordedAlert(title, message, isError));
                alertLatch.countDown();
            }

            @Override
            public void displayEquipmentTable(List<EquipmentRowViewData> rows) {
            }
        });

        control.fetchAllEquipment();

        assertTrue(alertLatch.await(2, TimeUnit.SECONDS), "Expected timeout alert within 2 seconds");
        assertEquals(1, alerts.size());
        assertEquals("Connection Error", alerts.get(0).title());
        assertTrue(alerts.get(0).isError());
        assertTrue(alerts.get(0).message().toLowerCase().contains("timed out"));
    }

    @Test
    void runtimeExceptionInPushViewDoesNotPropagateOutOfOnPush() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        control.setInventoryView(new InventoryView() {
            @Override
            public void refreshView() {
            }

            @Override
            public void showAlert(String title, String message, boolean isError) {
            }

            @Override
            public void displayEquipmentTable(List<EquipmentRowViewData> rows) {
                throw new IllegalStateException("Simulated UI error");
            }
        });

        ArrayList<Equipment> pushed = new ArrayList<>();
        pushed.add(new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 2, 420, LocalDateTime.now(), 2));

        assertDoesNotThrow(() ->
                fakeClient.simulateServerMessage(MessageEnvelope.push(MessageAction.BROADCAST_UPDATE, pushed)));
    }

    private record RecordedAlert(String title, String message, boolean isError) {
    }

    private static final class RecordingInventoryView implements InventoryView {
        private final List<List<EquipmentRowViewData>> tableSnapshots = new ArrayList<>();
        private final List<RecordedAlert> alerts = new ArrayList<>();

        @Override
        public void refreshView() {
        }

        @Override
        public void showAlert(String title, String message, boolean isError) {
            alerts.add(new RecordedAlert(title, message, isError));
        }

        @Override
        public void displayEquipmentTable(List<EquipmentRowViewData> rows) {
            tableSnapshots.add(rows);
        }

        private List<EquipmentRowViewData> lastRows() {
            return tableSnapshots.get(tableSnapshots.size() - 1);
        }
    }
}
