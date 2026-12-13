package server.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import server.dao.ResourceDAO;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit and concurrency tests for {@link ResourceControl} using an in-memory
 * thread-safe {@link ResourceDAO} double (no external MySQL required).
 */
class ResourceControlTest {

    private InMemoryResourceDAO fakeDao;
    private ResourceControl control;

    @BeforeEach
    void setUp() {
        fakeDao = new InMemoryResourceDAO();
        fakeDao.seed(new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.AVAILABLE, 1, 420, LocalDateTime.now(), 1));
        fakeDao.seed(new Equipment(103, EquipmentType.BULLDOZER, EquipmentStatus.OUT_OF_SERVICE, 2, 1540, LocalDateTime.now(), 1));
        fakeDao.seed(new Equipment(105, EquipmentType.GENERATOR, EquipmentStatus.RESERVED, 2, 630, LocalDateTime.now(), 1));
        control = new ResourceControl(fakeDao);
    }

    /** Verifies that {@link ResourceControl#getAllEquipment()} returns all seeded equipment rows. */
    @Test
    void getAllEquipmentReturnsSeededItems() {
        List<Equipment> list = control.getAllEquipment();
        assertEquals(3, list.size());
        assertEquals(101, list.get(0).getEquipmentId());
        assertEquals(EquipmentStatus.AVAILABLE, list.get(0).getStatus());
    }

    /** Verifies that a valid optimistic update succeeds, updates fields, and increments {@code version}. */
    @Test
    void updateEquipmentStatusSucceedsWithMatchingVersionAndIncrementsVersion() {
        boolean won = control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 2, 1, 10);
        assertTrue(won);

        Equipment updated = fakeDao.get(101);
        assertEquals(EquipmentStatus.RESERVED, updated.getStatus());
        assertEquals(2, updated.getCurrentStationId());
        assertEquals(2, updated.getVersion());
    }

    /** Verifies that a second client submitting a stale {@code version} receives a conflict ({@code false}). */
    @Test
    void updateEquipmentStatusRejectsStaleVersionConflict() {
        assertTrue(control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 2, 1, 10));
        // Second client still holds version 1 -> must fail with conflict (false)
        assertFalse(control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, 3, 1, 11));
    }

    /** Verifies that {@code Reserved} and {@code OutOfService} items can be released back to {@code Available}. */
    @Test
    void allowsReleasingReservedOrOutOfServiceItemBackToAvailable() {
        // Item 105 is Reserved (v1) -> releasing back to Available must succeed
        assertTrue(control.updateEquipmentStatus(105, EquipmentStatus.AVAILABLE, 1, 1, 10));
        assertEquals(EquipmentStatus.AVAILABLE, fakeDao.get(105).getStatus());
        assertEquals(2, fakeDao.get(105).getVersion());

        // Item 103 is OutOfService (v1) -> returning to Available must succeed
        assertTrue(control.updateEquipmentStatus(103, EquipmentStatus.AVAILABLE, 2, 1, 10));
        assertEquals(EquipmentStatus.AVAILABLE, fakeDao.get(103).getStatus());
        assertEquals(2, fakeDao.get(103).getVersion());
    }

    /** Verifies that reserving a non-{@code Available} item is rejected even when {@code version} matches. */
    @Test
    void rejectsReservingItemThatIsNotAvailable() {
        // Item 103 is OutOfService (v1) -> reserving it must be rejected even with correct version
        assertFalse(control.updateEquipmentStatus(103, EquipmentStatus.RESERVED, 1, 1, 10));
        assertEquals(EquipmentStatus.OUT_OF_SERVICE, fakeDao.get(103).getStatus());
        assertEquals(1, fakeDao.get(103).getVersion());
    }

    /**
     * Simulates 3 concurrent client threads racing to reserve Equipment #101 with {@code version = 1}
     * using a {@link CountDownLatch} start gate, asserting exactly 1 winner and 2 conflicts.
     */
    @Test
    void threeConcurrentThreadsUpdatingItem101ProduceExactlyOneWinnerAndTwoConflicts() throws Exception {
        int clientCount = 3;
        ExecutorService pool = Executors.newFixedThreadPool(clientCount);
        CountDownLatch ready = new CountDownLatch(clientCount);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger winners = new AtomicInteger(0);
        AtomicInteger conflicts = new AtomicInteger(0);

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < clientCount; i++) {
            final int targetStation = i + 2;
            final int actorId = i + 1;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    startGate.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                boolean success = control.updateEquipmentStatus(101, EquipmentStatus.RESERVED, targetStation, 1, actorId);
                if (success) {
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

        assertEquals(1, winners.get(), "Exactly one client must win the optimistic lock");
        assertEquals(2, conflicts.get(), "The other two clients must receive a conflict");
        assertEquals(2, fakeDao.get(101).getVersion());
        assertEquals(EquipmentStatus.RESERVED, fakeDao.get(101).getStatus());
    }

    /**
     * Thread-safe in-memory stub mimicking JdbcResourceDAO's optimistic locking SQL semantics.
     */
    private static class InMemoryResourceDAO implements ResourceDAO {
        private final Map<Integer, Equipment> store = new LinkedHashMap<>();

        synchronized void seed(Equipment eq) {
            store.put(eq.getEquipmentId(), eq);
        }

        synchronized Equipment get(int id) {
            return store.get(id);
        }

        @Override
        public synchronized List<Equipment> findAllEquipment() throws SQLException {
            return new ArrayList<>(store.values());
        }

        @Override
        public synchronized int updateEquipmentStatusOptimistic(
                int equipmentId,
                EquipmentStatus status,
                int stationId,
                int expectedVersion) throws SQLException {
            Equipment current = store.get(equipmentId);
            if (current == null || current.getVersion() != expectedVersion) {
                return 0;
            }
            if (status == EquipmentStatus.RESERVED && current.getStatus() != EquipmentStatus.AVAILABLE) {
                return 0;
            }
            Equipment next = new Equipment(
                    current.getEquipmentId(),
                    current.getEquipmentType(),
                    status,
                    stationId,
                    current.getEngineHours(),
                    LocalDateTime.now(),
                    current.getVersion() + 1);
            store.put(equipmentId, next);
            return 1;
        }
    }
}
