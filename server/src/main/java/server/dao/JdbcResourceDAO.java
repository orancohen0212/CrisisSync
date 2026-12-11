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
 */
public class JdbcResourceDAO implements ResourceDAO {

    private static final String SELECT_ALL_SQL =
            "SELECT equipment_id, equipment_type, status, current_station_id, "
                    + "engine_hours, last_status_update, version "
                    + "FROM Equipment "
                    + "ORDER BY equipment_id";

    private static final String UPDATE_TO_RESERVED_SQL =
            "UPDATE Equipment "
                    + "SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1 "
                    + "WHERE equipment_id = ? AND status = 'Available' AND version = ?";

    private static final String UPDATE_GENERAL_SQL =
            "UPDATE Equipment "
                    + "SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1 "
                    + "WHERE equipment_id = ? AND version = ?";

    private final DBConnection dbConnection;

    public JdbcResourceDAO(DBConnection dbConnection) {
        this.dbConnection = Objects.requireNonNull(dbConnection, "dbConnection must not be null");
    }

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

    @Override
    public int updateEquipmentStatusOptimistic(
            int equipmentId,
            EquipmentStatus status,
            int stationId,
            int expectedVersion) throws SQLException {
        Objects.requireNonNull(status, "status must not be null");

        String sql = (status == EquipmentStatus.RESERVED)
                ? UPDATE_TO_RESERVED_SQL
                : UPDATE_GENERAL_SQL;

        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status.getDbValue());
            stmt.setInt(2, stationId);
            stmt.setInt(3, equipmentId);
            stmt.setInt(4, expectedVersion);

            return stmt.executeUpdate();
        }
    }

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
