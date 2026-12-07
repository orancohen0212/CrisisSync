package server.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.protocol.MessageAction;
import common.protocol.ProtocolMessage;

import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * Test-only race condition check: 3 stations try to RESERVE equipment #101 at the same moment,
 * all with version 1. Expected: exactly one WINNER, two CONFLICT replies, everyone gets the broadcast.
 * Run TestServerMain first.
 */
public class RaceTest {

    public static void main(String[] args) throws Exception {
        List<TestClient> stations = List.of(
                new TestClient("Station-A", "localhost", 5555),
                new TestClient("Station-B", "localhost", 5555),
                new TestClient("Station-C", "localhost", 5555));

        // 1. connect all 3 stations
        for (TestClient s : stations) {
            s.openConnection();
        }
        Thread.sleep(500); // give the server time to register them

        // 2. the starting gun
        CountDownLatch startGun = new CountDownLatch(1);

        for (int i = 0; i < stations.size(); i++) {
            TestClient station = stations.get(i);
            int targetStation = 3 + i; // A -> station 3, B -> station 4, C -> station 5

            new Thread(() -> {
                try {
                    // build the request: reserve #101 for targetStation, expecting version 1
                    Equipment request = Equipment.forUpdateRequest(101, EquipmentStatus.RESERVED, targetStation, 1);

                    startGun.await(); // wait at the starting line

                    // send the request to the server as an UPDATE_EQUIPMENT envelope (sender user id 0)
                    ProtocolMessage msg = ProtocolMessage.request(MessageAction.UPDATE_EQUIPMENT, request, 0);
                    station.sendToServer(msg);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();
        }

        Thread.sleep(300); // let all 3 threads reach the starting line
        System.out.println("=== 3, 2, 1 ... GO! ===");
        startGun.countDown(); // fire!

        // 3. wait for all replies, then disconnect
        Thread.sleep(2000);
        for (TestClient s : stations) {
            s.closeConnection();
        }
    }
}