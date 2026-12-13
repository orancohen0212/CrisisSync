package server.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import server.dao.ResourceDAO;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Server-side domain controller for equipment inventory management.
 * Matches {@code ResourceControl} in ClassDiagram.puml, including the association
 * {@code ResourceControl "1" -- "1" ResourceDAO : manages inventory}.
 *
 * <p>Called directly by {@code CrisisSyncServer} (Partner 2) and delegates persistence
 * to {@link ResourceDAO} (Partner 1), translating Optimistic Locking row counts
 * ({@code 1} vs. {@code 0}) into boolean success / conflict outcomes.
 */
public class ResourceControl {

    private final ResourceDAO resourceDAO;

    /**
     * Creates a {@code ResourceControl} with the injected {@link ResourceDAO}.
     * Accepting the interface allows tests and server stubs to inject an in-memory DAO.
     *
     * @param resourceDAO DAO implementation used for equipment persistence
     */
    public ResourceControl(ResourceDAO resourceDAO) {
        this.resourceDAO = Objects.requireNonNull(resourceDAO, "resourceDAO must not be null");
    }

    /**
     * Loads all equipment rows ordered by {@code equipment_id} (used by {@code GET_EQUIPMENT}
     * and after updates to build the {@code BROADCAST_UPDATE} snapshot).
     *
     * @return list of all equipment records in the database
     * @throws RuntimeException if a database access error occurs
     */
    public List<Equipment> getAllEquipment() {
        try {
            return resourceDAO.findAllEquipment();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load equipment list from database", e);
        }
    }

    /**
     * Attempts an optimistic update of a single equipment item ({@code UPDATE_EQUIPMENT}).
     *
     * <p>Validates input arguments before delegating to {@link ResourceDAO#updateEquipmentStatusOptimistic}.
     * Database failures are wrapped in {@link RuntimeException} (not {@link IllegalStateException},
     * which is reserved for {@code CONFLICT} in the UML exception mapping) rather than returning {@code false},
     * so {@code CrisisSyncServer} can distinguish a server error ({@code ERROR}) from an optimistic
     * locking conflict ({@code CONFLICT}).
     *
     * @param equipmentId     target {@code equipment_id} (must be positive)
     * @param status          requested new {@link EquipmentStatus} (must not be {@code null})
     * @param stationId       requested new {@code current_station_id} (must be positive)
     * @param expectedVersion version last observed by the client (must be positive)
     * @param actorId         requesting user/client id (used for error diagnostics; {@code 0} in prototype)
     * @return {@code true} if exactly 1 row was updated (winner);
     *         {@code false} if 0 rows were updated due to an Optimistic Locking conflict
     * @throws IllegalArgumentException if any numeric parameter is non-positive
     * @throws NullPointerException     if {@code status} is {@code null}
     * @throws RuntimeException         if a database access error occurs
     */
    public boolean updateEquipmentStatus(
            int equipmentId,
            EquipmentStatus status,
            int stationId,
            int expectedVersion,
            int actorId) {
        // Validate input parameters before hitting the database
        if (equipmentId <= 0) {
            throw new IllegalArgumentException("equipmentId must be positive: " + equipmentId);
        }
        Objects.requireNonNull(status, "status must not be null");
        if (stationId <= 0) {
            throw new IllegalArgumentException("stationId must be positive: " + stationId);
        }
        if (expectedVersion <= 0) {
            throw new IllegalArgumentException("expectedVersion must be positive: " + expectedVersion);
        }

        try {
            int affectedRows = resourceDAO.updateEquipmentStatusOptimistic(
                    equipmentId, status, stationId, expectedVersion);
            // 1 row updated -> winner (true); 0 rows updated -> optimistic locking conflict (false)
            return affectedRows == 1;
        } catch (SQLException e) {
            // Propagate real DB failures as RuntimeException so they map to ERROR, never CONFLICT
            throw new RuntimeException(
                    "Failed to update equipment #" + equipmentId + " (actorId=" + actorId + ")", e);
        }
    }
}
