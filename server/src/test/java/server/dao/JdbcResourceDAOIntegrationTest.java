package server.dao;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import server.control.ResourceControl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Live MySQL integration &amp; concurrency tests for {@link JdbcResourceDAO} and {@link ResourceControl}.
 *
 * <p>To run against your local MySQL server, pass your password via:
 * {@code -Dcrisissync.db.password=YOUR_PASSWORD} (or environment variable {@code CRISISSYNC_DB_PASSWORD}).
 * If MySQL is unreachable, tests are skipped cleanly so teammates without local MySQL can still build.
 */
class JdbcResourceDAOIntegrationTest {

    private static DBConnection dbConnection;
    private static JdbcResourceDAO dao;
    private static ResourceControl control;
    private static boolean dbAvailable;
    private static String connectionError = "";

    @BeforeAll
    static void checkDatabase() {
        dbConnection = new DBConnection();
        dao = new JdbcResourceDAO(dbConnection);
        control = new ResourceControl(dao);
        try (Connection ignored = dbConnection.getConnection()) {
            dbAvailable = true;
        } catch (SQLException e) {
            dbAvailable = false;
            connectionError = e.getMessage();
        }
    }

    /** Verifies that {@link JdbcResourceDAO#findAllEquipment()} loads the 5 seeded rows (101-105) from MySQL. */
    @Test
    void findAllEquipmentLoadsFiveSeededItemsFromMySql() throws SQLException {
        Assumptions.assumeTrue(dbAvailable,
                "Skipping live MySQL test (configure -Dcrisissync.db.password=...): " + connectionError);

        List<Equipment> items = dao.findAllEquipment();
        assertTrue(items.size() >= 5, "Expected at least 5 equipment rows in crisissync_proto.Equipment");
        assertEquals(101, items.get(0).getEquipmentId());
    }

    /**
     * Launches 3 concurrent threads against live MySQL to reserve Equipment #101 simultaneously,
     * asserting 1 winner and 2 optimistic-locking conflicts, then restores row #101 to its seed state.
     */
    @Test
    void threeThreadsUpdatingEquipment101ConcurrentlyInMySqlProduceOneWinnerAndTwoConflicts() throws Exception {
        Assumptions.assumeTrue(dbAvailable,
                "Skipping live MySQL test (configure -Dcrisissync.db.password=...): " + connectionError);

        resetItem101ToInitialState();
        try {
            int clientCount = 3;
            ExecutorService pool = Executors.newFixedThreadPool(clientCount);
            CountDownLatch ready = new CountDownLatch(clientCount);
            CountDownLatch startGate = new CountDownLatch(1);
            AtomicInteger winners = new AtomicInteger(0);
            AtomicInteger conflicts = new AtomicInteger(0);

            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < clientCount; i++) {
                final int station = i + 2;
                final int actorId = i + 1;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        startGate.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    boolean won = control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, station, 1, actorId);
                    if (won) {
                        winners.incrementAndGet();
                    } else {
                        conflicts.incrementAndGet();
                    }
                }));
            }

            ready.await();
            startGate.countDown();
            for (Future<?> f : futures) {
                f.get();
            }
            pool.shutdown();

            assertEquals(1, winners.get(), "Exactly one thread must win the MySQL optimistic lock");
            assertEquals(2, conflicts.get(), "Two threads must receive a conflict (0 rows affected)");

            // Verify releasing back to Available works with the new version (2)
            assertTrue(control.updateEquipmentStatus(101, EquipmentStatus.AVAILABLE, 1, 2, 99));
        } finally {
            resetItem101ToInitialState();
        }
    }

    private void resetItem101ToInitialState() throws SQLException {
        String resetSql = "UPDATE Equipment "
                + "SET status = 'Available', current_station_id = 1, last_status_update = NOW(), version = 1 "
                + "WHERE equipment_id = 101";
        try (Connection conn = dbConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(resetSql)) {
            stmt.executeUpdate();
        }
    }
}
