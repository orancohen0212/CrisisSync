package server.control;

import common.protocol.ProtocolMessage;
import ocsf.server.AbstractServer;
import ocsf.server.ConnectionToClient;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * OCSF server of CrisisSync. Matches CrisisSyncServer in ClassDiagram.puml.
 * Routes client requests to ResourceControl, replies to the requester,
 * broadcasts committed updates and reports every event to ServerMonitorView.
 */
public class CrisisSyncServer extends AbstractServer {

    private final Map<Integer, ConnectionToClient> activeConnections = new ConcurrentHashMap<>();
    private final Map<Integer, ClientConnectionViewData> clientRows = new ConcurrentHashMap<>();
    private final AtomicInteger nextClientId = new AtomicInteger(1);
    private final ResourceControl resourceControl;
    private final ServerMonitorView monitorView;

    public CrisisSyncServer(int port, ResourceControl resourceControl, ServerMonitorView monitorView) {
        super(port);
        this.resourceControl = resourceControl;
        this.monitorView = monitorView;
    }

    @Override
    protected void clientConnected(ConnectionToClient client) {
        // Step 1: give the new station a number (1, 2, 3...)
        int id = nextClientId.getAndIncrement();

        // Step 2: find out the station's IP address and computer name
        String ip = client.getInetAddress().getHostAddress();
        String host = client.getInetAddress().getHostName();

        // Step 3: save them inside the connection (after a disconnect we can't ask anymore)
        client.setInfo("id", id);
        client.setInfo("ip", ip);
        client.setInfo("host", host);

        // Step 4: add the station to the two lists
        activeConnections.put(id, client);
        clientRows.put(id, new ClientConnectionViewData(host, ip, true));

        // Step 5: update the monitor
        monitorView.updateConnectedClientsTable(new ArrayList<>(clientRows.values()));
        monitorView.appendConcurrencyLog("Client #" + id + " connected: " + ip + " (" + host + ")");
    }

    @Override
    protected synchronized void clientDisconnected(ConnectionToClient client) {
        // TODO step 2
    }

    @Override
    protected synchronized void clientException(ConnectionToClient client, Throwable exception) {
        // TODO step 2 (an abrupt disconnect arrives here, not in clientDisconnected)
    }

    @Override
    protected void handleMessageFromClient(Object msg, ConnectionToClient client) {
        // TODO step 3
    }

    public void broadcastStatusUpdate(ProtocolMessage updateMsg) {
        sendToAllClients(updateMsg);
    }
}