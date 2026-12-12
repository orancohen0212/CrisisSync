package server.control;

import common.entity.Equipment;
import common.protocol.MessageAction;
import il.ac.braude.ocsfplus.client.EnhancedClient;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;

import java.util.List;

/** Test-only station: connects to the server and prints every reply and push it receives. */
public class TestClient extends EnhancedClient {

    private final String name;

    public TestClient(String name, String host, int port) {
        super(host, port);
        this.name = name;
        // server pushes (broadcast after a winner, or the unicast refresh before a CONFLICT)
        onPush(MessageAction.BROADCAST_UPDATE, push -> print("PUSH", push));
    }

    /** Prints one message, e.g. "[Station-A] REPLY UPDATE_EQUIPMENT status=OK error=null". */
    public void print(String kind, MessageEnvelope msg) {
        System.out.println("[" + name + "] " + kind + " " + msg.getAction()
                + " status=" + msg.getStatus() + " error=" + msg.getErrorMessage());

        if (msg.getPayload() instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Equipment e && e.getEquipmentId() == 101) {
                    System.out.println("[" + name + "] Equipment #101: status=" + e.getStatus()
                            + " station=" + e.getCurrentStationId() + " version=" + e.getVersion());
                }
            }
        }
    }
}