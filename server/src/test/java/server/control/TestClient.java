package server.control;

import common.entity.Equipment;
import common.protocol.ProtocolMessage;
import ocsf.client.AbstractClient;

import java.util.List;

/** Test-only station: connects to the server and prints every message it receives. */
public class TestClient extends AbstractClient {

    private final String name;

    public TestClient(String name, String host, int port) {
        super(host, port);
        this.name = name;
    }

    @Override
    protected void handleMessageFromServer(Object msg) {
        ProtocolMessage reply = (ProtocolMessage) msg;

        // print: station name, action, success, error message
        // e.g. "[Station-A] UPDATE_EQUIPMENT success=true error=null"
        System.out.println("[" + name + "] " + reply.getAction() + " success=" + reply.isSuccess() + " error=" + reply.getErrorMessage());

        // if the payload is a list of equipment - print equipment #101 (status, station, version)
        if (reply.getPayload() instanceof List<?> list) {
            for (Object o : list) {
                Equipment e = (Equipment) o;
                if (e.getEquipmentId() == 101) {
                    System.out.println("[" + name + "] Equipment #101: status=" + e.getStatus() +
                            " station=" + e.getCurrentStationId() + " version=" + e.getVersion());
                }
            }
        }
    }
}