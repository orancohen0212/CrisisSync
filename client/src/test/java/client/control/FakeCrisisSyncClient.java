package client.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import common.protocol.MessageAction;
import common.protocol.ProtocolMessage;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-memory test double for {@link CrisisSyncClient} so Partner 3 can test
 * {@link ResourceClientControl}, {@code LoginUI}, and {@code LogisticsUI}
 * before the real OCSF client/server integration is ready.
 */
public class FakeCrisisSyncClient extends CrisisSyncClient {

    private boolean connected;
    private String lastHost;
    private int lastPort;
    private IOException connectFailure;
    private IOException sendFailure;
    private ResourceClientControl control;
    private final List<ProtocolMessage> sentMessages = new CopyOnWriteArrayList<>();
    private final InMemoryEquipmentStore sharedStore;

    public FakeCrisisSyncClient() {
        this(null);
    }

    public FakeCrisisSyncClient(InMemoryEquipmentStore sharedStore) {
        this.sharedStore = sharedStore;
        if (sharedStore != null) {
            sharedStore.registerClient(this);
        }
    }

    @Override
    public void setResourceClientControl(ResourceClientControl resourceClientControl) {
        super.setResourceClientControl(resourceClientControl);
        this.control = resourceClientControl;
    }

    @Override
    public void connectToServer(String host, int port) throws IOException {
        this.lastHost = host;
        this.lastPort = port;
        if (connectFailure != null) {
            throw connectFailure;
        }
        this.connected = true;
    }

    @Override
    public void sendRequest(ProtocolMessage message) throws IOException {
        if (sendFailure != null) {
            throw sendFailure;
        }
        sentMessages.add(message);
        if (sharedStore != null) {
            sharedStore.handleRequest(this, message);
        }
    }

    @Override
    public boolean isClientConnected() {
        return connected;
    }

    public void simulateServerMessage(ProtocolMessage message) {
        if (control != null) {
            control.handleResourcePushUpdate(message);
        }
    }

    public void setConnectFailure(IOException connectFailure) {
        this.connectFailure = connectFailure;
    }

    public void setSendFailure(IOException sendFailure) {
        this.sendFailure = sendFailure;
    }

    public String getLastHost() {
        return lastHost;
    }

    public int getLastPort() {
        return lastPort;
    }

    public List<ProtocolMessage> getSentMessages() {
        return Collections.unmodifiableList(sentMessages);
    }

    public ProtocolMessage getLastSentMessage() {
        return sentMessages.isEmpty() ? null : sentMessages.get(sentMessages.size() - 1);
    }

    /**
     * Thread-safe in-memory simulation of the prototype {@code Equipment} table and
     * Optimistic Locking rules defined in {@code server.dao.ResourceDAO}.
     */
    public static class InMemoryEquipmentStore {
        private final Map<Integer, Equipment> rows = new LinkedHashMap<>();
        private final List<FakeCrisisSyncClient> connectedClients = new CopyOnWriteArrayList<>();

        public InMemoryEquipmentStore() {
            LocalDateTime seedTime = LocalDateTime.of(2026, 12, 8, 9, 0, 0);
            seed(new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.AVAILABLE, 1, 420, seedTime, 1));
            seed(new Equipment(102, EquipmentType.FIRE_TRUCK, EquipmentStatus.AVAILABLE, 1, 890, seedTime, 1));
            seed(new Equipment(103, EquipmentType.BULLDOZER, EquipmentStatus.OUT_OF_SERVICE, 2, 1540, seedTime, 1));
            seed(new Equipment(104, EquipmentType.DECONTAMINATION_TENT, EquipmentStatus.AVAILABLE, 3, 110, seedTime, 1));
            seed(new Equipment(105, EquipmentType.GENERATOR, EquipmentStatus.RESERVED, 2, 630, seedTime, 1));
        }

        private void seed(Equipment eq) {
            rows.put(eq.getEquipmentId(), copyOf(eq));
        }

        public void registerClient(FakeCrisisSyncClient client) {
            connectedClients.add(client);
        }

        public void handleRequest(FakeCrisisSyncClient sender, ProtocolMessage request) {
            if (request == null || request.getAction() == null) {
                return;
            }
            switch (request.getAction()) {
                case GET_EQUIPMENT -> {
                    ArrayList<Equipment> snapshot = snapshot();
                    sender.simulateServerMessage(ProtocolMessage.success(MessageAction.GET_EQUIPMENT, snapshot));
                }
                case UPDATE_EQUIPMENT -> processOptimisticUpdate(sender, (Equipment) request.getPayload());
                default -> sender.simulateServerMessage(
                        ProtocolMessage.error(request.getAction(), "Unsupported action in prototype"));
            }
        }

        private synchronized void processOptimisticUpdate(FakeCrisisSyncClient sender, Equipment updateReq) {
            Equipment current = rows.get(updateReq.getEquipmentId());
            if (current == null) {
                sender.simulateServerMessage(
                        ProtocolMessage.conflict(
                                "Equipment #" + updateReq.getEquipmentId() + " was not found.",
                                snapshot()));
                return;
            }

            boolean versionMatches = current.getVersion() == updateReq.getVersion();
            boolean availableIfReserving = updateReq.getStatus() != EquipmentStatus.RESERVED
                    || current.getStatus() == EquipmentStatus.AVAILABLE;

            if (!versionMatches || !availableIfReserving) {
                sender.simulateServerMessage(
                        ProtocolMessage.conflict(
                                "Equipment #" + updateReq.getEquipmentId()
                                        + " was modified concurrently (current status: "
                                        + current.getStatus() + ", v" + current.getVersion() + ").",
                                snapshot()));
                return;
            }

            Equipment updated = new Equipment(
                    current.getEquipmentId(),
                    current.getEquipmentType(),
                    updateReq.getStatus(),
                    updateReq.getCurrentStationId(),
                    current.getEngineHours(),
                    LocalDateTime.now(),
                    current.getVersion() + 1);
            rows.put(updated.getEquipmentId(), updated);

            sender.simulateServerMessage(ProtocolMessage.success(MessageAction.UPDATE_EQUIPMENT, copyOf(updated)));
            ArrayList<Equipment> broadcastSnapshot = snapshot();
            for (FakeCrisisSyncClient client : connectedClients) {
                client.simulateServerMessage(ProtocolMessage.broadcast(broadcastSnapshot));
            }
        }

        public synchronized ArrayList<Equipment> snapshot() {
            ArrayList<Equipment> copy = new ArrayList<>(rows.size());
            for (Equipment eq : rows.values()) {
                copy.add(copyOf(eq));
            }
            return copy;
        }

        private static Equipment copyOf(Equipment source) {
            return new Equipment(
                    source.getEquipmentId(),
                    source.getEquipmentType(),
                    source.getStatus(),
                    source.getCurrentStationId(),
                    source.getEngineHours(),
                    source.getLastStatusUpdate(),
                    source.getVersion());
        }
    }
}
