package client.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import common.protocol.MessageAction;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;

import java.io.IOException;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-memory test double for {@link CrisisSyncClient} so Partner 3 can test
 * {@link ResourceClientControl}, {@code LoginUI}, and {@code LogisticsUI}
 * against the OCSF+ {@link MessageEnvelope} / {@link CompletableFuture} / {@code onPush}
 * contract without opening a live socket.
 */
public class FakeCrisisSyncClient extends CrisisSyncClient {

    private String lastHost;
    private int lastPort;
    private IOException connectFailure;
    private IOException sendFailure;
    private final List<MessageEnvelope> sentMessages = new CopyOnWriteArrayList<>();
    private final Map<String, CompletableFuture<MessageEnvelope>> fakePendingRequests = new ConcurrentHashMap<>();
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
    public void connectToServer(String host, int port) throws IOException {
        this.lastHost = host;
        this.lastPort = port;
        if (connectFailure != null) {
            throw connectFailure;
        }
    }

    @Override
    public CompletableFuture<MessageEnvelope> sendRequest(Enum<?> action, Serializable payload) {
        if (sendFailure != null) {
            return CompletableFuture.failedFuture(sendFailure);
        }
        MessageEnvelope request = MessageEnvelope.request(action, payload);
        CompletableFuture<MessageEnvelope> future = new CompletableFuture<>();
        fakePendingRequests.put(request.getCorrelationId(), future);
        sentMessages.add(request);

        if (sharedStore != null) {
            sharedStore.handleRequest(this, request);
        }
        return future;
    }

    /**
     * Delivers a simulated server {@link MessageEnvelope} through {@link #handleMessageFromServer(Object)},
     * exercising both {@link CompletableFuture} correlation (for replies) and {@code EnhancedClient.onPush}
     * dispatch (for server pushes).
     */
    public void simulateServerMessage(MessageEnvelope envelope) {
        handleMessageFromServer(envelope);
    }

    /**
     * Simulates an abrupt server disconnect by failing all pending futures and invoking {@code connectionClosed()}.
     */
    public void simulateDisconnect(String reason) {
        IOException error = new IOException(reason != null ? reason : "Connection closed");
        for (String corrId : new ArrayList<>(fakePendingRequests.keySet())) {
            CompletableFuture<MessageEnvelope> future = fakePendingRequests.remove(corrId);
            if (future != null && !future.isDone()) {
                future.completeExceptionally(error);
            }
        }
        connectionClosed();
    }

    @Override
    protected void handleMessageFromServer(Object msg) {
        if (msg instanceof MessageEnvelope envelope && !envelope.isPush()) {
            CompletableFuture<MessageEnvelope> future = fakePendingRequests.remove(envelope.getCorrelationId());
            if (future != null) {
                future.complete(envelope);
            }
        }
        // Delegate to EnhancedClient so real onPush listeners are invoked for push envelopes.
        super.handleMessageFromServer(msg);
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

    public List<MessageEnvelope> getSentMessages() {
        return Collections.unmodifiableList(sentMessages);
    }

    public MessageEnvelope getLastSentMessage() {
        return sentMessages.isEmpty() ? null : sentMessages.get(sentMessages.size() - 1);
    }

    /**
     * Thread-safe in-memory simulation of the prototype {@code Equipment} table and
     * Optimistic Locking rules defined in {@code server.dao.ResourceDAO} and {@code WORK_PLAN.md}.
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

        public void handleRequest(FakeCrisisSyncClient sender, MessageEnvelope request) {
            if (request == null || request.getAction() == null) {
                return;
            }
            if (request.isAction(MessageAction.GET_EQUIPMENT)) {
                sender.simulateServerMessage(MessageEnvelope.ok(request, MessageEnvelope.serializableList(snapshot())));
            } else if (request.isAction(MessageAction.UPDATE_EQUIPMENT)) {
                processOptimisticUpdate(sender, request, request.payloadAs(Equipment.class));
            } else {
                sender.simulateServerMessage(MessageEnvelope.error(request, "Unsupported action in prototype"));
            }
        }

        private synchronized void processOptimisticUpdate(
                FakeCrisisSyncClient sender,
                MessageEnvelope request,
                Equipment updateReq) {
            Equipment current = rows.get(updateReq.getEquipmentId());
            if (current == null) {
                sender.simulateServerMessage(
                        MessageEnvelope.notFound(request, "Equipment #" + updateReq.getEquipmentId() + " was not found."));
                return;
            }

            boolean versionMatches = current.getVersion() == updateReq.getVersion();
            boolean availableIfReserving = updateReq.getStatus() != EquipmentStatus.RESERVED
                    || current.getStatus() == EquipmentStatus.AVAILABLE;

            if (!versionMatches || !availableIfReserving) {
                // OCSF+ conflict flow: send unicast BROADCAST_UPDATE push first (since conflict has payload == null),
                // then reply with CONFLICT.
                sender.simulateServerMessage(
                        MessageEnvelope.push(MessageAction.BROADCAST_UPDATE, MessageEnvelope.serializableList(snapshot())));
                sender.simulateServerMessage(
                        MessageEnvelope.conflict(
                                request,
                                "Equipment #" + updateReq.getEquipmentId()
                                        + " was modified concurrently (current status: "
                                        + current.getStatus() + ", v" + current.getVersion() + ")."));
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

            // OCSF+ success flow: broadcast BROADCAST_UPDATE push to all clients, then return OK to sender.
            ArrayList<Equipment> broadcastSnapshot = MessageEnvelope.serializableList(snapshot());
            for (FakeCrisisSyncClient client : connectedClients) {
                client.simulateServerMessage(MessageEnvelope.push(MessageAction.BROADCAST_UPDATE, broadcastSnapshot));
            }
            sender.simulateServerMessage(MessageEnvelope.ok(request, copyOf(updated)));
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
