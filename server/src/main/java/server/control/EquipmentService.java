package server.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;

import java.util.List;

/**
 * Day 1 Contract between the OCSF server router ({@code CrisisSyncServer}, Partner 2)
 * and the server domain/persistence layer ({@code ResourceControl} + {@code ResourceDAO}, Partner 1).
 *
 * <p>Method names and parameter lists match {@code ResourceControl} in ClassDiagram.puml.
 * Partner 2 can test {@code CrisisSyncServer} against a local stub implementation of this interface
 * while Partner 1 develops {@code ResourceControl} and {@code JdbcResourceDAO} in parallel.
 */
public interface EquipmentService {

    /**
     * Returns all equipment records from the database.
     *
     * @return ordered list of all equipment items
     */
    List<Equipment> getAllEquipment();

    /**
     * Attempts an optimistic update/reservation of a single equipment item.
     *
     * @param equipmentId     target equipment ID
     * @param status          desired new status
     * @param stationId       desired new station ID
     * @param expectedVersion version last observed by the requesting client
     * @param actorId         identifier of the requesting user/client (0 if unauthenticated in prototype)
     * @return {@code true} if the update succeeded (1 DB row updated);
     *         {@code false} if rejected due to an Optimistic Locking / Race Condition conflict (0 rows updated)
     */
    boolean updateEquipmentStatus(
            int equipmentId,
            EquipmentStatus status,
            int stationId,
            int expectedVersion,
            int actorId);
}
