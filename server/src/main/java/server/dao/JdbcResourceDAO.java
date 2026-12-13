package server.dao;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * MySQL JDBC implementation of {@link ResourceDAO} using {@link PreparedStatement}
 * and Optimistic Locking ({@code version} column).
 *
 * <p>This is the only class in the server module that executes SQL against the
 * {@code Equipment} table, keeping persistence concerns isolated from {@code ResourceControl}
 * and {@code CrisisSyncServer}.
 */
public class JdbcResourceDAO implements ResourceDAO {

    /** Fetches all equipment rows ordered deterministically by primary key. */
    private static final String SELECT_ALL_SQL =
            "SELECT equipment_id, equipment_type, status, current_station_id, "
                    + "engine_hours, last_status_update, version "
                    + "FROM Equipment "
                    + "ORDER BY equipment_id";

    /**
     * Optimistic update used when reserving equipment: enforces both {@code status = 'Available'}
     * and {@code version = ?} so non-available or concurrently modified units cannot be double-reserved.
     */
    private static final String UPDATE_TO_RESERVED_SQL =
            "UPDATE Equipment "
                    + "SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1 "
                    + "WHERE equipment_id = ? AND status = 'Available' AND version = ?";

    /**
     * Optimistic update used when transitioning to {@code Available} or {@code OutOfService}:
     * enforces {@code version = ?} to prevent lost updates while still allowing reserved or
     * out-of-service units to be released back to {@code Available}.
     */
    private static final String UPDATE_GENERAL_SQL =
            "UPDATE Equipment "
                    + "SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1 "
                    + "WHERE equipment_id = ? AND version = ?";

    private final DBConnection dbConnection;

    /**
     * Creates a JDBC DAO backed by the given {@link DBConnection} factory.
     *
     * @param dbConnection connection factory used to open a fresh JDBC connection per operation
     */
    public JdbcResourceDAO(DBConnection dbConnection) {
        this.dbConnection = Objects.requireNonNull(dbConnection, "dbConnection must not be null");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Uses {@code try-with-resources} to guarantee the JDBC {@link Connection},
     * {@link PreparedStatement}, and {@link ResultSet} are always closed.
     */
    @Override
    public List<Equipment> findAllEquipment() throws SQLException {
        List<Equipment> result = new ArrayList<>();

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(SELECT_ALL_SQL);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                result.add(mapRow(rs));
            }
        }

        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Executes an atomic InnoDB row update using a parameterized {@link PreparedStatement}
     * to prevent SQL injection and race conditions.
     */
    @Override
    public int updateEquipmentStatusOptimistic(
            int equipmentId,
            EquipmentStatus status,
            int stationId,
            int expectedVersion) throws SQLException {
        Objects.requireNonNull(status, "status must not be null");

        // Enforce status = 'Available' only when reserving; allow releasing Reserved/OutOfService items
        String sql = (status == EquipmentStatus.RESERVED)
                ? UPDATE_TO_RESERVED_SQL
                : UPDATE_GENERAL_SQL;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status.getDbValue());
            stmt.setInt(2, stationId);
            stmt.setInt(3, equipmentId);
            stmt.setInt(4, expectedVersion);

            // Returns 1 if this transaction won the optimistic lock, or 0 on conflict
            return stmt.executeUpdate();
        }
    }

    /**
     * Maps the current row of the given {@link ResultSet} to an {@link Equipment} entity.
     *
     * @param rs result set positioned at a valid {@code Equipment} row
     * @return populated {@link Equipment} domain object
     * @throws SQLException if any expected column cannot be read
     */
    private Equipment mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("equipment_id");
        EquipmentType type = EquipmentType.fromDbValue(rs.getString("equipment_type"));
        EquipmentStatus status = EquipmentStatus.fromDbValue(rs.getString("status"));
        int stationId = rs.getInt("current_station_id");
        int engineHours = rs.getInt("engine_hours");
        Timestamp ts = rs.getTimestamp("last_status_update");
        LocalDateTime lastUpdate = (ts != null) ? ts.toLocalDateTime() : null;
        int version = rs.getInt("version");

        return new Equipment(id, type, status, stationId, engineHours, lastUpdate, version);
    }
}
