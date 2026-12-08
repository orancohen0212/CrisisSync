package client.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import common.protocol.MessageAction;
import common.protocol.ProtocolMessage;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit and integration-style tests for {@link ResourceClientControl} using {@link FakeCrisisSyncClient}.
 */
class ResourceClientControlTest {

    @Test
    void fetchAllEquipmentSendsGetEquipmentRequest() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        control.fetchAllEquipment();

        ProtocolMessage sent = fakeClient.getLastSentMessage();
        assertNotNull(sent);
        assertEquals(MessageAction.GET_EQUIPMENT, sent.getAction());
        assertNull(sent.getPayload());
    }

    @Test
    void getEquipmentResponseMapsEntitiesToRowViewData() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        fakeClient.setResourceClientControl(control);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        LocalDateTime now = LocalDateTime.of(2026, 12, 8, 10, 15, 0);
        ArrayList<Equipment> serverRows = new ArrayList<>();
        serverRows.add(new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.AVAILABLE, 1, 420, now, 1));
        serverRows.add(new Equipment(102, EquipmentType.FIRE_TRUCK, EquipmentStatus.RESERVED, 2, 890, now, 3));

        fakeClient.simulateServerMessage(ProtocolMessage.success(MessageAction.GET_EQUIPMENT, serverRows));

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

        ProtocolMessage sent = fakeClient.getLastSentMessage();
        assertNotNull(sent);
        assertEquals(MessageAction.UPDATE_EQUIPMENT, sent.getAction());
        assertInstanceOf(Equipment.class, sent.getPayload());

        Equipment payload = (Equipment) sent.getPayload();
        assertEquals(101, payload.getEquipmentId());
        assertEquals(EquipmentStatus.RESERVED, payload.getStatus());
        assertEquals(4, payload.getCurrentStationId());
        assertEquals(2, payload.getVersion());
    }

    @Test
    void updateSuccessShowsNonErrorSuccessAlert() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        fakeClient.setResourceClientControl(control);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        Equipment updated = new Equipment(
                101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 3, 420, LocalDateTime.now(), 2);
        fakeClient.simulateServerMessage(ProtocolMessage.success(MessageAction.UPDATE_EQUIPMENT, updated));

        assertEquals(1, view.alerts.size());
        RecordedAlert alert = view.alerts.get(0);
        assertEquals("Success", alert.title());
        assertFalse(alert.isError());
        assertTrue(alert.message().contains("#101"));
    }

    @Test
    void broadcastUpdateAutomaticallyUpdatesTable() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        fakeClient.setResourceClientControl(control);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        ArrayList<Equipment> pushed = new ArrayList<>();
        pushed.add(new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 2, 420, LocalDateTime.now(), 2));

        fakeClient.simulateServerMessage(ProtocolMessage.broadcast(pushed));

        assertEquals(1, view.tableSnapshots.size());
        assertEquals(EquipmentStatus.RESERVED, view.lastRows().get(0).getStatus());
        assertEquals(2, view.lastRows().get(0).getStationId());
        assertEquals(2, view.lastRows().get(0).getVersion());
        assertTrue(view.alerts.isEmpty());
    }

    @Test
    void conflictErrorRefreshesTableAndShowsConflictAlert() {
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient();
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        fakeClient.setResourceClientControl(control);
        RecordingInventoryView view = new RecordingInventoryView();
        control.setInventoryView(view);

        ArrayList<Equipment> latestRows = new ArrayList<>();
        latestRows.add(new Equipment(
                101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 2, 420, LocalDateTime.now(), 2));

        fakeClient.simulateServerMessage(
                ProtocolMessage.conflict("Equipment #101 already reserved by station 2", latestRows));

        assertEquals(1, view.tableSnapshots.size());
        assertEquals(2, view.lastRows().get(0).getVersion());
        assertEquals(1, view.alerts.size());
        RecordedAlert alert = view.alerts.get(0);
        assertEquals("Conflict", alert.title());
        assertTrue(alert.isError());
        assertTrue(alert.message().contains("101"));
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
    }

    @Test
    void twoClientRaceConditionSimulationProducesOneWinnerAndOneConflictAndSyncsBothViews() {
        FakeCrisisSyncClient.InMemoryEquipmentStore store = new FakeCrisisSyncClient.InMemoryEquipmentStore();

        FakeCrisisSyncClient clientA = new FakeCrisisSyncClient(store);
        ResourceClientControl controlA = new ResourceClientControl(clientA);
        clientA.setResourceClientControl(controlA);
        RecordingInventoryView viewA = new RecordingInventoryView();
        controlA.setInventoryView(viewA);

        FakeCrisisSyncClient clientB = new FakeCrisisSyncClient(store);
        ResourceClientControl controlB = new ResourceClientControl(clientB);
        clientB.setResourceClientControl(controlB);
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
