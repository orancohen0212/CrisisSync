package server.dao;

import common.entity.Equipment;
import common.enums.EquipmentStatus;

import java.sql.SQLException;
import java.util.List;

/**
 * Data Access Object contract for the MySQL {@code Equipment} table.
 * Matches ResourceDAO in ClassDiagram.puml (Assignment 2 prototype subset).
 *
 * <p>Owned by Partner 1 (DB &amp; Concurrency), implemented by {@code JdbcResourceDAO}
 * using JDBC {@code PreparedStatement} exclusively on the server side.
 */
public interface ResourceDAO {

    /**
     * Loads all rows from the {@code Equipment} table ordered by {@code equipment_id}.
     *
     * @return list of all equipment items in the database
     * @throws SQLException if a database access error occurs
     */
    List<Equipment> findAllEquipment() throws SQLException;

    /**
     * Atomically updates an equipment item's status and station using Optimistic Locking.
     *
     * <p>Concurrency rules (Assignment 2, Option A):
     * <ul>
     *   <li>Always sets {@code last_status_update = NOW()} and increments {@code version = version + 1}.</li>
     *   <li>When {@code status == EquipmentStatus.RESERVED}, enforces:
     *       {@code WHERE equipment_id = ? AND status = 'Available' AND version = ?}.</li>
     *   <li>When {@code status != EquipmentStatus.RESERVED} (e.g., releasing back to Available
     *       or marking OutOfService), enforces:
     *       {@code WHERE equipment_id = ? AND version = ?}.</li>
     * </ul>
     *
     * @param equipmentId     target {@code equipment_id}
     * @param status          new {@link EquipmentStatus}
     * @param stationId       new {@code current_station_id}
     * @param expectedVersion version last observed by the client
     * @return number of affected rows: {@code 1} if the update won the lock, {@code 0} on Race Condition conflict
     * @throws SQLException if a database access error occurs
     */
    int updateEquipmentStatusOptimistic(
            int equipmentId,
            EquipmentStatus status,
            int stationId,
            int expectedVersion) throws SQLException;
}
