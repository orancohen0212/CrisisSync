package server.control;

import common.protocol.ProtocolMessage;
import ocsf.server.AbstractServer;
import ocsf.server.ConnectionToClient;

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
        // TODO step 2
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