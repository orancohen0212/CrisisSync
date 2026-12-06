package common.protocol;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies OCSF wire compatibility (Java serialization round-trip) and DB enum mapping
 * for the shared common package.
 */
class ContractSerializationTest {

    @Test
    void enumDbValueRoundTripMatchesAssignmentSql() {
        assertEquals(EquipmentType.AMBULANCE, EquipmentType.fromDbValue("Ambulance"));
        assertEquals(EquipmentType.FIRE_TRUCK, EquipmentType.fromDbValue("FireTruck"));
        assertEquals(EquipmentType.BULLDOZER, EquipmentType.fromDbValue("Bulldozer"));
        assertEquals(EquipmentType.DECONTAMINATION_TENT, EquipmentType.fromDbValue("DecontaminationTent"));
        assertEquals(EquipmentType.GENERATOR, EquipmentType.fromDbValue("Generator"));

        assertEquals(EquipmentStatus.AVAILABLE, EquipmentStatus.fromDbValue("Available"));
        assertEquals(EquipmentStatus.RESERVED, EquipmentStatus.fromDbValue("Reserved"));
        assertEquals(EquipmentStatus.OUT_OF_SERVICE, EquipmentStatus.fromDbValue("OutOfService"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void protocolMessageWithEquipmentListSerializesOverWire() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 6, 14, 30, 0);
        ArrayList<Equipment> list = new ArrayList<>();
        list.add(new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.AVAILABLE, 1, 420, now, 1));
        list.add(new Equipment(102, EquipmentType.FIRE_TRUCK, EquipmentStatus.RESERVED, 2, 890, now, 2));

        ProtocolMessage outbound = ProtocolMessage.broadcast(list);
        ProtocolMessage inbound = roundTrip(outbound);

        assertEquals(MessageAction.BROADCAST_UPDATE, inbound.getAction());
        assertTrue(inbound.isSuccess());
        assertNotNull(inbound.getMessageId());
        assertNotNull(inbound.getTimestamp());

        ArrayList<Equipment> deserialized = (ArrayList<Equipment>) inbound.getPayload();
        assertEquals(2, deserialized.size());
        assertEquals(list.get(0), deserialized.get(0));
        assertTrue(deserialized.get(0).isAvailable());
        assertFalse(deserialized.get(1).isAvailable());
    }

    @Test
    void updateRequestAndConflictMessagesSerializeOverWire() throws Exception {
        Equipment updateReq = Equipment.forUpdateRequest(101, EquipmentStatus.RESERVED, 3, 1);
        ProtocolMessage reqMsg = roundTrip(ProtocolMessage.request(MessageAction.UPDATE_EQUIPMENT, updateReq, 0));
        assertEquals(MessageAction.UPDATE_EQUIPMENT, reqMsg.getAction());
        Equipment receivedReq = (Equipment) reqMsg.getPayload();
        assertEquals(101, receivedReq.getEquipmentId());
        assertEquals(EquipmentStatus.RESERVED, receivedReq.getStatus());
        assertEquals(3, receivedReq.getCurrentStationId());
        assertEquals(1, receivedReq.getVersion());

        ProtocolMessage conflictMsg = roundTrip(
                ProtocolMessage.conflict("Equipment #101 was already reserved by another station", new ArrayList<>()));
        assertEquals(MessageAction.CONFLICT_ERROR, conflictMsg.getAction());
        assertFalse(conflictMsg.isSuccess());
        assertTrue(conflictMsg.getErrorMessage().contains("101"));
    }

    private static ProtocolMessage roundTrip(ProtocolMessage message) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(message);
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            return (ProtocolMessage) ois.readObject();
        }
    }
}
