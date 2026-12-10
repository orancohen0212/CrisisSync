package common.protocol;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import common.enums.ReportType;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import il.ac.braude.ocsfplus.protocol.ResponseStatus;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies OCSF+ wire compatibility (Java serialization round-trip) and DB enum mapping
 * for the shared common package and {@link MessageEnvelope}.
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
    void broadcastPushWithEquipmentListSerializesOverWire() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 6, 14, 30, 0);
        List<Equipment> list = List.of(
                new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.AVAILABLE, 1, 420, now, 1),
                new Equipment(102, EquipmentType.FIRE_TRUCK, EquipmentStatus.RESERVED, 2, 890, now, 2));

        MessageEnvelope outbound = MessageEnvelope.push(
                MessageAction.BROADCAST_UPDATE,
                MessageEnvelope.serializableList(list));
        MessageEnvelope inbound = roundTrip(outbound);

        assertTrue(inbound.isPush());
        assertTrue(inbound.isOk());
        assertTrue(inbound.isAction(MessageAction.BROADCAST_UPDATE));
        assertEquals(ResponseStatus.OK, inbound.getStatus());

        ArrayList<Equipment> deserialized = inbound.payloadAs(ArrayList.class);
        assertEquals(2, deserialized.size());
        assertEquals(list.get(0), deserialized.get(0));
        assertTrue(deserialized.get(0).isAvailable());
        assertFalse(deserialized.get(1).isAvailable());
    }

    @Test
    void updateRequestAndResponseStatusesSerializeOverWire() throws Exception {
        Equipment updateReq = Equipment.forUpdateRequest(101, EquipmentStatus.RESERVED, 3, 1);
        MessageEnvelope reqMsg = roundTrip(MessageEnvelope.request(MessageAction.UPDATE_EQUIPMENT, updateReq));
        assertFalse(reqMsg.isPush());
        assertTrue(reqMsg.isAction(MessageAction.UPDATE_EQUIPMENT));
        assertNotNull(reqMsg.getCorrelationId());

        Equipment receivedReq = reqMsg.payloadAs(Equipment.class);
        assertEquals(101, receivedReq.getEquipmentId());
        assertEquals(EquipmentStatus.RESERVED, receivedReq.getStatus());
        assertEquals(3, receivedReq.getCurrentStationId());
        assertEquals(1, receivedReq.getVersion());

        Equipment updated = new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 3, 420,
                LocalDateTime.of(2026, 12, 9, 12, 0, 0), 2);
        MessageEnvelope okMsg = roundTrip(MessageEnvelope.ok(reqMsg, updated));
        assertTrue(okMsg.isOk());
        assertEquals(reqMsg.getCorrelationId(), okMsg.getCorrelationId());
        assertEquals(updated, okMsg.payloadAs(Equipment.class));

        MessageEnvelope conflictMsg = roundTrip(
                MessageEnvelope.conflict(reqMsg, "Equipment #101 was already reserved by another station"));
        assertTrue(conflictMsg.isAction(MessageAction.UPDATE_EQUIPMENT));
        assertEquals(reqMsg.getCorrelationId(), conflictMsg.getCorrelationId());
        assertEquals(ResponseStatus.CONFLICT, conflictMsg.getStatus());
        assertNull(conflictMsg.getPayload());
        assertTrue(conflictMsg.getErrorMessage().contains("101"));

        MessageEnvelope notFoundMsg = roundTrip(MessageEnvelope.notFound(reqMsg, "Report missing"));
        assertEquals(ResponseStatus.NOT_FOUND, notFoundMsg.getStatus());

        MessageEnvelope badRequestMsg = roundTrip(MessageEnvelope.badRequest(reqMsg, "Package mismatch"));
        assertEquals(ResponseStatus.BAD_REQUEST, badRequestMsg.getStatus());

        MessageEnvelope errorMsg = roundTrip(MessageEnvelope.error(reqMsg, "Unauthorized"));
        assertEquals(ResponseStatus.ERROR, errorMsg.getStatus());
    }

    @Test
    void requestDtosAndReportReadyPushSerializeOverWire() throws Exception {
        ReservePackageRequest reserveReq = new ReservePackageRequest(42, List.of(101, 102, 205));
        MessageEnvelope reserveEnvelope = roundTrip(MessageEnvelope.request(MessageAction.RESERVE_PACKAGE, reserveReq));
        assertTrue(reserveEnvelope.isAction(MessageAction.RESERVE_PACKAGE));
        ReservePackageRequest decodedReserve = reserveEnvelope.payloadAs(ReservePackageRequest.class);
        assertEquals(42, decodedReserve.getTaskId());
        assertEquals(List.of(101, 102, 205), decodedReserve.getResourceIds());

        ReportRequest reportReq = new ReportRequest(ReportType.SLA_COMPLIANCE, "2026-11");
        MessageEnvelope reportEnvelope = roundTrip(MessageEnvelope.request(MessageAction.VIEW_REPORT, reportReq));
        assertTrue(reportEnvelope.isAction(MessageAction.VIEW_REPORT));
        ReportRequest decodedReport = reportEnvelope.payloadAs(ReportRequest.class);
        assertEquals(ReportType.SLA_COMPLIANCE, decodedReport.getReportType());
        assertEquals("2026-11", decodedReport.getTargetMonth());

        MessageEnvelope readyPush = roundTrip(MessageEnvelope.push(MessageAction.REPORT_READY, "2026-11"));
        assertTrue(readyPush.isPush());
        assertTrue(readyPush.isAction(MessageAction.REPORT_READY));
        assertEquals("2026-11", readyPush.payloadAs(String.class));

        assertThrows(DateTimeParseException.class,
                () -> new ReportRequest(ReportType.SLA_COMPLIANCE, "2026/11"));
    }

    private static MessageEnvelope roundTrip(MessageEnvelope message) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(message);
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            return (MessageEnvelope) ois.readObject();
        }
    }
}
