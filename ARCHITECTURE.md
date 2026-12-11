# CrisisSync — Architecture Documentation

## 1. Team Details & Responsibility Matrix
**Group:** G01 (Group 1) · **Course:** 61756 Software Engineering Methods · **Assignment 2**

| Partner | Member | Area of responsibility | Main classes / artifacts | Documentation |
| :--- | :--- | :--- | :--- | :--- |
| Partner 1 | Lihi Elias | Database & concurrency | `sql/crisissync_proto.sql` (run in MySQL Workbench), `DBConnection`, `JdbcResourceDAO` (implements `ResourceDAO`), `ResourceControl`, optimistic-locking and concurrency tests | Section 4 (database layer and race-condition prevention) |
| Partner 2 | Yasmin Askarov | OCSF+ server & protocol logic | `CrisisSyncServer` (`extends EnhancedServer`): `GET_EQUIPMENT` / `UPDATE_EQUIPMENT` handlers, winner broadcast, conflict reply, client connect/disconnect reporting; server test doubles and race test; Visual Paradigm model | Section 3 (design patterns) |
| Partner 3 | Oran Cohen | Client UI & client control | `LoginUI`, `LogisticsUI` (`extends JavaFxView`, implements `InventoryView`), `ResourceClientControl`, `EquipmentRowViewData`, client tests; migration of `common` and the UML to `braude-ocsf-plus` | Section 2 (UML diagrams) |
| Partner 4 | Amit Asaf | OCSF+ client connection, server monitor UI & packaging | `CrisisSyncClient` (`extends EnhancedClient`), `ClientLauncher`, `ServerMonitorUI` (implements `ServerMonitorView`), `ServerLauncher`, maven-shade packaging of `G01_Prototype_Server.jar` and `G01_Prototype_Client.jar` | Section 1, `SPRINT_BACKLOG.md`, `README.md` (Build & Run) |

Every member also took part in the shared work: the requirements and UML model (Assignment 1 and Part A), the shared `common` package, integration day (10.12), the 4-computer rehearsal, and reviewing each other's code before the defense. Product Owner and Scrum Master roles are listed in `SPRINT_BACKLOG.md`.

## 2. UML Diagrams
<!-- TODO (Partner 3): Embed the 6 exported PNG diagrams from Visual Paradigm 18.1. -->

## 3. Design Patterns
<!-- TODO (Partner 2): Document Strategy and Simple Factory patterns. -->

## 4. Database Layer & Race Condition Prevention (Optimistic Locking)

### 4.1 Database Schema (`crisissync_proto`)
The Assignment 2 prototype persists equipment state in a MySQL 8.0 database (`crisissync_proto`) initialized via `sql/crisissync_proto.sql`. The single prototype table `Equipment` stores:

| Column | Type | Description |
|---|---|---|
| `equipment_id` | `INT PRIMARY KEY` | Unique identifier for each equipment unit (`101`–`105` in seed data). |
| `equipment_type` | `VARCHAR(50) NOT NULL` | Type of equipment (`Ambulance`, `FireTruck`, `Bulldozer`, `DecontaminationTent`, `Generator`). |
| `status` | `VARCHAR(30) NOT NULL` | Current operational status (`Available`, `Reserved`, `OutOfService`). |
| `current_station_id` | `INT NOT NULL` | Station ID where the unit is currently assigned. |
| `engine_hours` | `INT NOT NULL` | Cumulative engine usage hours. |
| `last_status_update` | `DATETIME NOT NULL` | Server-side timestamp (`NOW()`) recorded on every status change. |
| `version` | `INT NOT NULL DEFAULT 1` | Monotonically increasing counter used for Optimistic Locking. |

### 4.2 Server-Side JDBC Connection Management (`server.dao.DBConnection`)
In accordance with the layered ECB architecture, database credentials and JDBC dependencies (`mysql-connector-j`) exist **exclusively on the server module** (`server.dao`); the client module never connects directly to MySQL.

`DBConnection` encapsulates JDBC connection creation with the following design choices:
- **Per-Operation Connections (Thread Safety):** Each DAO operation opens a fresh `java.sql.Connection` via `DBConnection.getConnection()` and closes it automatically using `try-with-resources`. Because OCSF+ dispatches concurrent client requests on separate worker threads, opening a dedicated connection per operation prevents thread contention and state corruption on shared JDBC connections.
- **Externalized Configuration (Security & Portability):** Default settings point to `localhost:3306/crisissync_proto` (`root`), while the JDBC URL, username, and password can be overridden via JVM system properties (`crisissync.db.*`), environment variables (`CRISISSYNC_DB_*`), or explicit constructor injection. This keeps personal credentials out of version control and allows seamless execution across lab machines during the live defense.

### 4.3 Data Access & Optimistic Locking (`JdbcResourceDAO` & `ResourceControl`)
To prevent **Race Conditions** when multiple dispatchers attempt to update or reserve the same equipment unit simultaneously (for example, 3 clients updating Equipment `#101` at the same instant), CrisisSync implements **Optimistic Locking** (Option A) using the `version` column in MySQL:

1. **Read Phase (`JdbcResourceDAO.findAllEquipment`):**  
   Each client receives the full list of `Equipment` rows ordered by `equipment_id`, including the current `version` of each item.
2. **Atomic Conditional Update (`JdbcResourceDAO.updateEquipmentStatusOptimistic`):**  
   All queries execute via JDBC `PreparedStatement` (preventing SQL injection) and atomically increment `version = version + 1` while recording `last_status_update = NOW()`:
   - **When transitioning to `Reserved`:**
     ```sql
     UPDATE Equipment
     SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1
     WHERE equipment_id = ? AND status = 'Available' AND version = ?
     ```
     This guarantees that only an `Available` unit with an unmodified `version` can be reserved.
   - **When transitioning to `Available` or `OutOfService`:**
     ```sql
     UPDATE Equipment
     SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1
     WHERE equipment_id = ? AND version = ?
     ```
     This still prevents concurrent lost updates via `version`, while allowing already `Reserved` or `OutOfService` items (such as `#103` and `#105`) to be released back to `Available`.
3. **Conflict Detection (`ResourceControl.updateEquipmentStatus`):**  
   `ResourceControl` is called directly by `CrisisSyncServer` and delegates persistence to `ResourceDAO`:
   - If `executeUpdate()` returns **`1`**, the requesting client won the atomic InnoDB row update → `updateEquipmentStatus(...)` returns `true`, enabling the server to confirm success (`MessageEnvelope.ok(...)` / `ResponseStatus.OK`) and broadcast the fresh state (`BROADCAST_UPDATE`) to all connected clients.
   - If `executeUpdate()` returns **`0`**, another transaction already modified the row (incrementing `version` or changing `status`) → `updateEquipmentStatus(...)` returns `false`, enabling the server to send a unicast `BROADCAST_UPDATE` push with the latest database snapshot followed by `MessageEnvelope.conflict(...)` (`ResponseStatus.CONFLICT`) to the losing client.

### 4.4 Concurrency Verification (JUnit 5)
The optimistic locking behavior is verified at two levels:
- **Unit & Concurrency Tests (`server.control.ResourceControlTest`):** Validates version increments, stale-version conflict rejection, releasing `Reserved`/`OutOfService` units back to `Available`, rejecting reservation of non-available units, and a 3-thread `CountDownLatch` race test on Equipment `#101` asserting **1 winner and 2 conflicts**.
- **Live MySQL Integration Test (`server.dao.JdbcResourceDAOIntegrationTest`):** Runs the same 3-thread concurrent update test directly against `crisissync_proto.Equipment` in MySQL 8.0 and resets `#101` back to its initial seed state after completion.
