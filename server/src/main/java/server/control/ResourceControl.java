package server.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import server.dao.ResourceDAO;

import java.util.List;
import java.util.Objects;

/**
 * Server control class for resources (Assignment 2 prototype subset).
 * Matches ResourceControl in ClassDiagram.puml, including the association
 * {@code ResourceControl "1" -- "1" ResourceDAO : manages inventory}.
 *
 * <p>Owned by Partner 1. {@code CrisisSyncServer} (Partner 2) calls these methods directly.
 * Partner 2 can test the server before the JDBC code is ready by passing an in-memory
 * fake {@link ResourceDAO} to the constructor.
 *
 * <p>SKELETON: the signatures are final, the bodies are still to be written.
 */
public class ResourceControl {

    private final ResourceDAO resourceDAO;

    public ResourceControl(ResourceDAO resourceDAO) {
        this.resourceDAO = Objects.requireNonNull(resourceDAO, "resourceDAO must not be null");
    }

    /**
     * Returns all equipment rows (GET_EQUIPMENT).
     *
     * @return all equipment ordered by equipment_id
     */
    public List<Equipment> getAllEquipment() {
        // TODO Partner 1: return resourceDAO.findAllEquipment(), wrapping SQLException in a RuntimeException
        throw new UnsupportedOperationException("ResourceControl.getAllEquipment - not implemented yet");
    }

    /**
     * Attempts an optimistic update of one equipment item (UPDATE_EQUIPMENT).
     *
     * @param equipmentId     target equipment_id
     * @param status          requested new status
     * @param stationId       requested new current_station_id
     * @param expectedVersion version last seen by the requesting client
     * @param actorId         requesting user/client id (0 in the prototype)
     * @return {@code true} if exactly 1 row was updated (winner);
     *         {@code false} on an Optimistic Locking conflict (0 rows updated).
     *         A database error is thrown as a RuntimeException, never returned as {@code false}.
     */
    public boolean updateEquipmentStatus(
            int equipmentId,
            EquipmentStatus status,
            int stationId,
            int expectedVersion,
            int actorId) {
        // TODO Partner 1: return resourceDAO.updateEquipmentStatusOptimistic(...) == 1
        throw new UnsupportedOperationException("ResourceControl.updateEquipmentStatus - not implemented yet");
    }
}
