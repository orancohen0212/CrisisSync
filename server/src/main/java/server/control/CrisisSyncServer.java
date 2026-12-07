package server.control;

import common.protocol.ProtocolMessage;
import ocsf.server.AbstractServer;
import ocsf.server.ConnectionToClient;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;

/**
 * OCSF server of CrisisSync. Matches CrisisSyncServer in ClassDiagram.puml.
 * Routes client requests to ResourceControl, replies to the requester,
 * broadcasts committed updates and reports every event to ServerMonitorView.
 */
public class CrisisSyncServer extends AbstractServer {

    private final Map<Integer, ConnectionToClient> activeConnections = new ConcurrentHashMap<>();
    private final ResourceControl resourceControl;
    private final ServerMonitorView monitorView;

    public CrisisSyncServer(int port, ResourceControl resourceControl, ServerMonitorView monitorView) {
        super(port);
        this.resourceControl = resourceControl;
        this.monitorView = monitorView;
    }

    @Override
    protected synchronized void clientConnected(ConnectionToClient client) {
        // Step 1: give the new station a number (1, 2, 3...)
        int id = activeConnections.size() + 1;

        // Step 2: find out the station's IP address and computer name
        String ip = client.getInetAddress().getHostAddress();
        String host = client.getInetAddress().getHostName();

        // Step 3: save them inside the connection (after a disconnect we can't ask anymore)
        client.setInfo("id", id);
        client.setInfo("ip", ip);
        client.setInfo("host", host);
        client.setInfo("connected", true);

        // Step 4: add the station to activeConnections (all stations of this session)
        activeConnections.put(id, client);

        // Step 5: update the monitor
        List<ClientConnectionViewData> rows = new ArrayList<>();
        for (ConnectionToClient c : activeConnections.values()) {
            rows.add(new ClientConnectionViewData(
                    (String) c.getInfo("host"),
                    (String) c.getInfo("ip"),
                    Boolean.TRUE.equals(c.getInfo("connected"))));
        }
        monitorView.updateConnectedClientsTable(rows);
        monitorView.appendConcurrencyLog("Client #" + id + " connected: " + ip + " (" + host + ")");
    }

    @Override
    protected synchronized void clientDisconnected(ConnectionToClient client) {
        // Step 1: read the notes
        Integer id = (Integer) client.getInfo("id");
        if (id == null || Boolean.FALSE.equals(client.getInfo("connected"))) {
            return; // never registered, or already marked as disconnected
        }
        String ip = (String) client.getInfo("ip");
        String host = (String) client.getInfo("host");

        // Step 2: change the "connected" note to false (the station STAYS in activeConnections)
        client.setInfo("connected", false);

        // Step 3: build the table and send it to the monitor
        List<ClientConnectionViewData> rows = new ArrayList<>();
        for (ConnectionToClient c : activeConnections.values()) {
            rows.add(new ClientConnectionViewData(
                    (String) c.getInfo("host"),
                    (String) c.getInfo("ip"),
                    Boolean.TRUE.equals(c.getInfo("connected"))));
        }
        monitorView.updateConnectedClientsTable(rows);

        // Step 4: log line
        monitorView.appendConcurrencyLog("Client #" + id + " disconnected: " + ip + " (" + host + ")");
    }

    @Override
    protected synchronized void clientException(ConnectionToClient client, Throwable exception) {
        clientDisconnected(client); // an abrupt disconnect is handled exactly like a normal one
    }

    @Override
    protected void handleMessageFromClient(Object msg, ConnectionToClient client) {
        // TODO step 3
    }

    public void broadcastStatusUpdate(ProtocolMessage updateMsg) {
        sendToAllClients(updateMsg);
    }
}