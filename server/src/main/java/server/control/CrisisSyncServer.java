package server.control;

import common.entity.Equipment;
import common.protocol.MessageAction;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import il.ac.braude.ocsfplus.server.EnhancedServer;
import ocsf.server.ConnectionToClient;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OCSF server of CrisisSync. Matches CrisisSyncServer in ClassDiagram.puml.
 * Routes client requests to ResourceControl, replies to the requester,
 * broadcasts committed updates and reports every event to ServerMonitorView.
 */
public class CrisisSyncServer extends EnhancedServer {

    private final Map<String, ClientConnectionViewData> clientRows = new ConcurrentHashMap<>();
    private final ResourceControl resourceControl;
    private final ServerMonitorView monitorView;

    /** Upper bound on automatic listener restarts in a row, so a broken server socket cannot loop forever. */
    private static final int MAX_LISTENER_RESTARTS = 5;
    /** Set when the OCSF accept loop stops because of an error (not because the server was stopped on purpose). */
    private volatile boolean listenerFailed = false;
    /** Restarts since the last successful client connection. */
    private volatile int listenerRestarts = 0;

    public CrisisSyncServer(int port, ResourceControl resourceControl, ServerMonitorView monitorView) {
        super(port);
        this.resourceControl = resourceControl;
        this.monitorView = monitorView;
        registerHandlers();
    }

    @Override
    protected void onClientConnected(String clientId, ConnectionToClient client) {
        // Step 1: read the station's IP address and computer name
        String ip = client.getInetAddress().getHostAddress();
        String host = client.getInetAddress().getHostName();

        // Step 2: save a CONNECTED row for this station
        clientRows.put(clientId, new ClientConnectionViewData(clientId, host, ip, true));

        // Step 3: refresh the monitor table and write a log line
        monitorView.updateConnectedClientsTable(new ArrayList<>(clientRows.values()));
        monitorView.appendConcurrencyLog(clientId + " connected from " + host + " (" + ip + ")");

        // Step 4: a station got through, so the listener is healthy again
        listenerRestarts = 0;
    }

    @Override
    protected void onClientDisconnected(String clientId, ConnectionToClient client, String reason) {
        // Step 1: find the row saved on connect (the socket is closed, so no IP can be read now)
        ClientConnectionViewData row = clientRows.get(clientId);
        if (row == null) {
            return;
        }

        // Step 2: replace it with the same station marked as DISCONNECTED (the station stays in the table)
        clientRows.put(clientId, new ClientConnectionViewData(clientId, row.getHostName(), row.getIpAddress(), false));

        // Step 3: refresh the monitor table and write a log line that includes the reason
        monitorView.updateConnectedClientsTable(new ArrayList<>(clientRows.values()));
        monitorView.appendConcurrencyLog(clientId + " disconnected: " + reason);
    }

    /**
     * Called by OCSF when the accept loop ends with an IOException, e.g. a station that drops
     * during the connection handshake. Not called when the server is stopped on purpose.
     */
    @Override
    protected void listeningException(Throwable exception) {
        // Step 1: remember that the loop stopped because of an error (serverStopped runs right after)
        listenerFailed = true;

        // Step 2: show the error on the monitor
        monitorView.appendConcurrencyLog("Listener error: " + exception.getClass().getSimpleName()
                + (exception.getMessage() != null ? " - " + exception.getMessage() : ""));
    }

    /**
     * Called by OCSF every time the accept loop ends. After an error, starts listening again on the
     * same port so new stations can still connect; after a normal stop (close), does nothing.
     */
    @Override
    protected void serverStopped() {
        // Step 1: a normal stop (window closed / close()) - nothing to do
        if (!listenerFailed) {
            return;
        }
        listenerFailed = false;

        // Step 2: too many failures in a row - stop trying and say so on the monitor
        if (listenerRestarts >= MAX_LISTENER_RESTARTS) {
            monitorView.appendConcurrencyLog("Listener stopped after " + MAX_LISTENER_RESTARTS
                    + " failed restarts - restart the server");
            return;
        }
        listenerRestarts++;

        // Step 3: start a new accept loop on the same port
        try {
            listen();
            monitorView.appendConcurrencyLog("Listener restarted on port " + getPort());
        } catch (IOException ex) {
            monitorView.appendConcurrencyLog("Listener could not be restarted: " + ex.getMessage());
        }
    }

    /** Registers one RequestHandler per MessageAction (Command Dispatcher, replaces the old switch). */
    private void registerHandlers() {

        // ===== GET_EQUIPMENT(Read action): return the full equipment table to the requesting station only =====
        registerHandler(MessageAction.GET_EQUIPMENT, (request, client) -> {
            String clientId = getSessionManager().getClientId(client);

            // Step 1: ask ResourceControl for all the equipment (serializable list)
            ArrayList<Equipment> equipmentList = MessageEnvelope.serializableList(resourceControl.getAllEquipment());

            // Step 2: log line, e.g. "CLIENT-1 GET_EQUIPMENT -> SELECT returned 5 rows"
            monitorView.appendConcurrencyLog(clientId + " GET_EQUIPMENT -> SELECT returned " + equipmentList.size() + " rows");

            // Step 3: reply to this station
            return MessageEnvelope.ok(request, equipmentList);
        });

        // ===== UPDATE_EQUIPMENT(Write action): optimistic-locking update, winner broadcast or conflict reply =====
        registerHandler(MessageAction.UPDATE_EQUIPMENT, (request, client) -> {
            String clientId = getSessionManager().getClientId(client);

            // Step 1: open the envelope - the payload must be an Equipment
            if (!(request.getPayload() instanceof Equipment req)) {
                monitorView.appendConcurrencyLog(clientId + " UPDATE_EQUIPMENT -> rejected: bad payload");
                return MessageEnvelope.badRequest(request, "UPDATE_EQUIPMENT needs an Equipment payload");
            }

            // Step 2: ask ResourceControl to update (the DATABASE decides who wins, by version)
            //         actorId = 0: the prototype has no LOGIN yet
            boolean won;
            try {
                won = resourceControl.updateEquipmentStatus(
                        req.getEquipmentId(), req.getStatus(), req.getCurrentStationId(), req.getVersion(), 0);
            } catch (IllegalArgumentException ex) {
                // invalid input (e.g. station id 0) -> BAD_REQUEST, as mapped in ClassDiagram.puml
                monitorView.appendConcurrencyLog(clientId + " UPDATE_EQUIPMENT -> rejected: " + ex.getMessage());
                return MessageEnvelope.badRequest(request, ex.getMessage());
            }

            // Step 3: read the latest table from the database
            ArrayList<Equipment> latestTable = MessageEnvelope.serializableList(resourceControl.getAllEquipment());

            if (won) {
                // Step 4a: WINNER - push the new table to ALL stations
                broadcastStatusUpdate(MessageEnvelope.push(MessageAction.BROADCAST_UPDATE, latestTable));
                // Step 4b: log, e.g. "CLIENT-1 UPDATE_EQUIPMENT -> WINNER: updated equipment #101 ..."
                monitorView.appendConcurrencyLog(clientId + " UPDATE_EQUIPMENT -> WINNER: updated equipment #"
                        + req.getEquipmentId() + " to status " + req.getStatus() + " @ station " + req.getCurrentStationId()
                        + " (version " + req.getVersion() + " -> " + (req.getVersion() + 1) + ")");
                // Step 4c: success reply to this station, with the latest table
                return MessageEnvelope.ok(request, latestTable);
            }

            // Step 5: the update failed - find the row in the latest table to see why
            Equipment current = null;
            for (Equipment row : latestTable) {
                if (row.getEquipmentId() == req.getEquipmentId()) {
                    current = row;
                }
            }

            // Step 5a: NOT a race - the row is missing, or nobody changed it (same version),
            //          so the DB rule rejected it (only Available equipment can be Reserved)
            if (current == null || current.getVersion() == req.getVersion()) {
                String reason = (current == null)
                        ? "Equipment #" + req.getEquipmentId() + " does not exist"
                        : "Equipment #" + req.getEquipmentId() + " is " + current.getStatus()
                        + " - only Available equipment can be reserved";
                monitorView.appendConcurrencyLog(clientId + " UPDATE_EQUIPMENT -> rejected: " + reason);
                return MessageEnvelope.badRequest(request, reason);
            }

            // Step 5b: LOSER - push the latest table ONLY to this station (conflict replies carry no payload)
            getSessionManager().sendToClient(client, MessageEnvelope.push(MessageAction.BROADCAST_UPDATE, latestTable));
            // Step 5c: log, e.g. "CLIENT-2 UPDATE_EQUIPMENT -> CONFLICT: ... (version 1 is outdated)"
            monitorView.appendConcurrencyLog(clientId + " UPDATE_EQUIPMENT -> CONFLICT: could not update equipment #"
                    + req.getEquipmentId() + " to status " + req.getStatus() + " @ station " + req.getCurrentStationId()
                    + " (version " + req.getVersion() + " is outdated)");
            // Step 5d: conflict reply to this station
            return MessageEnvelope.conflict(request, "Equipment #" + req.getEquipmentId() + " was updated by another station");
        });
    }

    /** Pushes an update to ALL connected stations (used after a winning UPDATE_EQUIPMENT). */
    public void broadcastStatusUpdate(MessageEnvelope updateMsg) {
        getSessionManager().broadcast(updateMsg);
    }

    /** Pushes a message only to the stations in one role group (e.g. "DISPATCHER"); used from Assignment 3. */
    public void notifyGroup(String groupName, MessageEnvelope pushMsg) {
        getSessionManager().sendToGroup(groupName, pushMsg);
    }
}