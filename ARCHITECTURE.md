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

### 2.1 Prototype Scope vs. Full System Model
The six UML diagrams below model the full CrisisSync system architecture, while the Assignment 2 codebase implements a focused distributed prototype around the `Equipment` table. For the prototype scope, a few infrastructure simplifications are sufficient and intentionally kept lightweight:
- **Database access:** `JdbcResourceDAO` opens per-operation JDBC connections via `server.dao.DBConnection` and uses single-row Optimistic Locking (`version` column), rather than introducing `JdbcBaseDAO` or a multi-statement `JdbcTransactionManager`.
- **Client connection:** `LoginUI` connects directly to the server via `CrisisSyncClient.connectToServer(ip, port)` (`onConnectClicked()`) without user authentication (`AuthClientControl`).
- **Entry points:** `ServerLauncher` and `ClientLauncher` bootstrap the JavaFX applications and runnable JARs.
- **ECB Dependency Inversion convention:** View interfaces (`InventoryView`, `ServerMonitorView`) and view models (`EquipmentRowViewData`, `ClientConnectionViewData`) carry the `<<boundary>>` stereotype in the class diagram because they define the UI boundary contract, but reside in `client.control` / `server.control` to keep package dependencies strictly one-way (`*.boundary` → `*.control`) with no cyclic dependencies.

### 2.2 Activity Diagram 1 — Resource Package Reservation & Release
<!-- TODO (Partner 3): Embed exported PNG from Visual Paradigm 18.1 (Activity1_ReserveAndRelease). -->

### 2.3 Activity Diagram 2 — SLA Report Generation & Viewing
<!-- TODO (Partner 3): Embed exported PNG from Visual Paradigm 18.1 (Activity2_SlaReport). -->

### 2.4 Package Diagram — Layered ECB Architecture
<!-- TODO (Partner 3): Embed exported PNG from Visual Paradigm 18.1 (PackageDiagram). -->

### 2.5 Class Diagram — Full ECB Model (OCSF+, JavaFX, JDBC & Design Patterns)
<!-- TODO (Partner 3): Embed exported PNG from Visual Paradigm 18.1 (ClassDiagram). -->

### 2.6 Sequence Diagram 1 — Resource Package Reservation, Race Condition & Completion
<!-- TODO (Partner 3): Embed exported PNG from Visual Paradigm 18.1 (Sequence1_ReserveResourcePackage). -->

### 2.7 Sequence Diagram 2 — Scheduled & On-Demand SLA Reports
<!-- TODO (Partner 3): Embed exported PNG from Visual Paradigm 18.1 (Sequence2_SlaReports). -->

## 3. Design Patterns
The ECB class diagram (section 5 of `uml/ClassDiagram.puml`) uses two patterns. Each serves a flexibility requirement from the CrisisSync story, and each is marked with a visible note in the diagram. Both belong to the full system and are implemented in Assignment 3. The Assignment 2 prototype covers only equipment status updates, so it does not use them yet.

### 3.1 Strategy: `AllocationStrategy` (main pattern)

**Requirement served.** The dispatcher can ask the system to allocate a task's resource package automatically (`ReservationControl.autoAllocatePackage(taskId, criteria, dispatcherId)`). There is more than one sensible criterion, and new criteria are expected later. Adding a criterion must not require changes to `ReservationControl`.

**Structure.**

| Role | Class | Responsibility |
| :--- | :--- | :--- |
| Strategy (abstract) | `AllocationStrategy` | Declares `selectBestResources(requiredPackage, availableResources, eventLocation) : List<Resource>` |
| Concrete strategy | `NearestLocationStrategy` | Picks the available resources closest to the event location (fastest arrival) |
| Concrete strategy | `BalancedUtilizationStrategy` | Picks the available resources with the lowest usage, spreading wear across the fleet |
| Context | `ReservationControl` | Holds an `AllocationStrategy` (`ReservationControl o-- AllocationStrategy : uses strategy`) and calls it without knowing the concrete class |

**How it works.** `autoAllocatePackage` selects the strategy that matches `criteria` and calls `selectBestResources(...)`. Then it reserves the returned resources in the same atomic transaction as a manual reservation (all-or-nothing, FR1.3). The selection algorithm changes, but the reservation and concurrency logic stays in one place.

**Benefit (Open-Closed Principle).** A new criterion, for example "least recently used", is one new subclass of `AllocationStrategy`. `ReservationControl`, the DAOs and the client do not change.

### 3.2 Simple Factory: `ReportGeneratorFactory` (supporting pattern)

**Requirement served.** The System Administrator generates management reports (the SLA report of FR2.1–FR2.3, and the resource-utilization report). `ReportControl` should not depend on how each report is built, and future report types should need minimal changes.

**Structure.**

| Role | Class | Responsibility |
| :--- | :--- | :--- |
| Product (abstract) | `ReportGenerator` | Declares `buildReport(targetMonth) : ManagementReport` |
| Concrete products | `SlaReportGenerator`, `UtilizationReportGenerator` | Build one report type each, from the DAO they receive in their constructor (`EventTaskDAO`, `ResourceDAO`) |
| Factory | `ReportGeneratorFactory` | `createGenerator(type : ReportType) : ReportGenerator` returns the right generator with its DAO already injected |
| Client | `ReportControl` | Asks the factory for a generator and calls `buildReport(targetMonth)` |

**Benefit.** `ReportControl` depends only on the abstract `ReportGenerator`, and `buildReport(targetMonth)` has the same signature for every report. A new report type is one new generator class, one `ReportType` value and one line in the factory.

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

Initial seed data (`version = 1` for all rows): `#101` (`Ambulance`, Station 1), `#102` (`FireTruck`, Station 1), and `#104` (`DecontaminationTent`, Station 3) start `Available`; `#103` (`Bulldozer`, Station 2) starts `OutOfService`; `#105` (`Generator`, Station 2) starts `Reserved`.

### 4.2 Server-Side JDBC Connection Management (`server.dao.DBConnection`)
In accordance with the layered ECB architecture, database credentials and JDBC dependencies (`mysql-connector-j`) exist **exclusively on the server module** (`server.dao`); the client module never connects directly to MySQL.

`DBConnection` encapsulates JDBC connection creation with the following design choices:
- **Per-Operation Connections (Thread Safety):** Each DAO operation opens a fresh `java.sql.Connection` via `DBConnection.getConnection()` and closes it automatically using `try-with-resources`. Because OCSF+ dispatches concurrent client requests on separate worker threads, opening a dedicated connection per operation prevents thread contention and state corruption on shared JDBC connections.
- **Externalized Configuration & Timeouts (Security & Portability):** Default settings point to `localhost:3306/crisissync_proto` (`root`) with bounded JDBC timeouts (`connectTimeout=5000&socketTimeout=10000`), while the JDBC URL, username, and password can be overridden via JVM system properties (`crisissync.db.*`), environment variables (`CRISISSYNC_DB_*`), or explicit constructor injection. This keeps personal credentials out of version control and allows seamless execution across lab machines during the live defense.
- **Assignment 2 Prototype vs. Full Assignment 3 Model:** In the full UML (`ClassDiagram.puml`), multi-table persistence across 5 DAOs is modeled via `JdbcBaseDAO` and `JdbcTransactionManager` (supporting multi-resource transactional locks in Assignment 3). Because the Assignment 2 prototype operates on a single table (`Equipment`) with single-statement atomic updates, `DBConnection` serves as the lightweight server-side connection factory injected into `JdbcResourceDAO`.

### 4.3 Data Access & Optimistic Locking (`JdbcResourceDAO` & `ResourceControl`)
To prevent **Race Conditions** when multiple dispatchers attempt to update or reserve the same equipment unit simultaneously (for example, 3 clients updating Equipment `#101` at the same instant), CrisisSync implements **Optimistic Locking** using the `version` column in MySQL:

1. **Read Phase (`JdbcResourceDAO.findAllEquipment`):**  
   Each client receives the full list of `Equipment` rows ordered by `equipment_id`, including the current `version` of each item.
2. **Atomic Conditional Update (`JdbcResourceDAO.updateEquipmentStatusOptimistic`):**  
   All queries execute via JDBC `PreparedStatement` (preventing SQL injection) and atomically increment `version = version + 1` while recording `last_status_update = NOW()`. Because MySQL InnoDB acquires an atomic **row-level exclusive lock (X-Lock)** on the matching primary-key row during `UPDATE`, concurrent threads are serialized at the row level: the first statement increments `version` (e.g., `1 -> 2`) and commits, causing all competing statements with the stale `version = 1` predicate to match zero rows:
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
   - If `executeUpdate()` returns **`1`**, the requesting client won the atomic InnoDB row update → `updateEquipmentStatus(...)` returns `true`, enabling the server to broadcast the fresh database snapshot (`BROADCAST_UPDATE`) to all connected clients and then confirm success (`MessageEnvelope.ok(...)` / `ResponseStatus.OK`) to the winning requester.
   - If `executeUpdate()` returns **`0`**, `updateEquipmentStatus(...)` returns `false`, and `CrisisSyncServer` inspects the latest row to distinguish two cases:
     - **Optimistic Locking Conflict (Race Condition):** when another transaction already incremented `version`, the server sends a unicast `BROADCAST_UPDATE` refresh push (reusing the same push action so the client updates its table via one unified listener) followed by `MessageEnvelope.conflict(...)` (`ResponseStatus.CONFLICT`) only to the losing client.
     - **Invalid Request (`BAD_REQUEST`, no push):** when the equipment ID does not exist, or the client's `version` is still current but the item is not `Available` for a `Reserved` transition (as well as invalid input arguments throwing `IllegalArgumentException`), the server returns `MessageEnvelope.badRequest(...)` (`ResponseStatus.BAD_REQUEST`) without broadcasting a push.
   - If a database error (`SQLException`) occurs, `ResourceControl` wraps and throws a `RuntimeException` (never returning `false` and never throwing `IllegalStateException`, which is reserved for `CONFLICT` in the UML), allowing `CrisisSyncServer` / `EnhancedServer` to return `ResponseStatus.ERROR`.

### 4.4 Concurrency Verification (JUnit 5)
The optimistic locking behavior is verified at two levels:
- **Unit & Concurrency Tests (`server.control.ResourceControlTest`):** Validates version increments, stale-version conflict rejection, releasing `Reserved`/`OutOfService` units back to `Available`, rejecting reservation of non-available units, and a 3-thread `CountDownLatch` race test on Equipment `#101` asserting **1 winner and 2 conflicts**.
- **Live MySQL Integration Test (`server.dao.JdbcResourceDAOIntegrationTest`):** Runs the same 3-thread concurrent update test directly against `crisissync_proto.Equipment` in MySQL 8.0 and resets `#101` back to its initial seed state after completion.
