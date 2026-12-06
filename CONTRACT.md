# CrisisSync — Day 1 Contract (Assignment 2 Prototype)

This document defines the shared Day 1 Contract so all 4 team members can develop and test their layers in parallel against stubs and integrate cleanly without breaking changes.

All class names, package names, fields, and method signatures strictly follow the finalized UML models in `uml/PackageDiagram.puml` and `uml/ClassDiagram.puml`.

---

## 1. Module & Package Architecture (Layered ECB)

| Maven Module | Packages | Allowed Dependencies | Owned By |
|---|---|---|---|
| `common` | `common.enums`, `common.entity`, `common.protocol` | Standard JDK 25 only | Partner 2 (shared by all) |
| `server` | `server.dao`, `server.control`, `server.boundary` | `common`, MySQL Connector/J, OCSF, JavaFX (JDK 25 Full) | Partner 1 (`dao`, `ResourceControl`), Partner 2 (`CrisisSyncServer`), Partner 4 (`ServerMonitorUI`) |
| `client` | `client.control`, `client.boundary` | `common`, OCSF, JavaFX (JDK 25 Full) | Partner 2 (`CrisisSyncClient`), Partner 3 (`ResourceClientControl`, `LoginUI`, `LogisticsUI`) |

**Strict Layering Rules (`PackageDiagram.puml`):**
- `client` NEVER depends on `server` or `mysql-connector-j`.
- `client.boundary` (`LoginUI`, `LogisticsUI`, `JavaFxView`) NEVER imports `common.entity`, `common.protocol`, or `ocsf` — it interacts only with `client.control` (`EquipmentView`, `EquipmentRowViewData`, `ResourceClientControl`) and `common.enums`.
- `server.boundary` (`ServerMonitorUI`) NEVER imports `server.dao`, `common.entity`, or `jdbc` — it implements `server.control.ServerMonitorView` and receives `ClientConnectionViewData`.
- Only `server.dao` uses JDBC (`PreparedStatement`).

---

## 2. Shared Data & Protocol (`common`)

### 2.1 Enums (`common.enums`)
- **`EquipmentType`**: `AMBULANCE("Ambulance")`, `FIRE_TRUCK("FireTruck")`, `BULLDOZER("Bulldozer")`, `DECONTAMINATION_TENT("DecontaminationTent")`, `GENERATOR("Generator")`.
  - Use `getDbValue()` when binding to MySQL `PreparedStatement`.
  - Use `EquipmentType.fromDbValue(rs.getString("equipment_type"))` when reading from `ResultSet`.
- **`EquipmentStatus`**: `AVAILABLE("Available")`, `RESERVED("Reserved")`, `OUT_OF_SERVICE("OutOfService")`.
  - Use `getDbValue()` / `EquipmentStatus.fromDbValue(...)` for MySQL conversion.

### 2.2 Entities (`common.entity`)
- **`Resource`** (`abstract`, `Serializable`): `resourceId`, `currentStationId`, `currentLocation`, `version`, `abstract boolean isAvailable()`.
- **`Equipment extends Resource`**:
  - `equipmentId` (alias for `resourceId`) <-> `equipment_id`
  - `equipmentType` <-> `equipment_type`
  - `status` <-> `status`
  - `currentStationId` <-> `current_station_id`
  - `engineHours` <-> `engine_hours`
  - `lastStatusUpdate` (`LocalDateTime`) <-> `last_status_update`
  - `version` (`int`) <-> `version` (Optimistic Locking counter)
  - Helper for update requests: `Equipment.forUpdateRequest(equipmentId, newStatus, newStationId, expectedVersion)`.

### 2.3 Protocol (`common.protocol`)
- **`ProtocolMessage`** (`Serializable`): `messageId`, `action`, `payload`, `success`, `errorMessage`, `senderUserId`, `timestamp`.
- **Active Prototype `MessageAction` Flows**:

| Flow | Direction | `action` | `success` | `payload` | Delivery |
|---|---|---|---|---|---|
| Load table | Client -> Server | `GET_EQUIPMENT` | `true` | `null` | `sendToServer` |
| Load reply | Server -> Client | `GET_EQUIPMENT` | `true` | `ArrayList<Equipment>` | `client.sendToClient` |
| Update / Reserve | Client -> Server | `UPDATE_EQUIPMENT` | `true` | `Equipment` (`forUpdateRequest`) | `sendToServer` |
| Update won | Server -> Winner | `UPDATE_EQUIPMENT` | `true` | `Equipment` (or updated list) | `client.sendToClient` (triggers green confirmation) |
| Live Sync | Server -> All Clients | `BROADCAST_UPDATE` | `true` | `ArrayList<Equipment>` | `sendToAllClients` (auto-refreshes all 3 tables) |
| Race Condition | Server -> Loser | `CONFLICT_ERROR` | `false` | `ArrayList<Equipment>` (latest DB state) | `client.sendToClient` (triggers Conflict Alert + syncs table) |

> **Important:** Always wrap lists in `new ArrayList<>(list)` before putting them into `ProtocolMessage.payload` so Java serialization over OCSF is guaranteed.

---

## 3. Layer Interfaces for Parallel Development

### 3.1 Server Side (`server.dao` & `server.control`)
- **`server.dao.ResourceDAO`** (Partner 1 implements `JdbcResourceDAO`):
  - `List<Equipment> findAllEquipment() throws SQLException`
  - `int updateEquipmentStatusOptimistic(int equipmentId, EquipmentStatus status, int stationId, int expectedVersion) throws SQLException`
    - When `status == EquipmentStatus.RESERVED`: `UPDATE Equipment SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1 WHERE equipment_id = ? AND status = 'Available' AND version = ?`
    - When `status != EquipmentStatus.RESERVED`: `UPDATE Equipment SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1 WHERE equipment_id = ? AND version = ?`
- **`server.control.EquipmentService`** (Partner 1 implements `ResourceControl implements EquipmentService`; Partner 2 injects it into `CrisisSyncServer`):
  - `List<Equipment> getAllEquipment()`
  - `boolean updateEquipmentStatus(int equipmentId, EquipmentStatus status, int stationId, int expectedVersion, int actorId)`
- **`server.control.ServerMonitorView`** (Partner 4 implements `ServerMonitorUI implements ServerMonitorView`; Partner 2 calls it from `CrisisSyncServer`):
  - `void updateConnectedClientsTable(List<ClientConnectionViewData> rows)`
  - `void appendConcurrencyLog(String entry)`

### 3.2 Client Side (`client.control` & `client.boundary`)
- **`client.control.EquipmentView extends InventoryView`** (Partner 3 implements `LogisticsUI extends JavaFxView implements EquipmentView`):
  - `void displayEquipmentTable(List<EquipmentRowViewData> rows)`
  - `void showSuccessMessage(String message)`
  - `void showConflictAlert(String message)`
  - `void showConnectionStatus(boolean connected, String serverInfo)`
  - `void showAlert(String title, String message, boolean isError)`
  - `void refreshView()`
- **`client.control.ClientTransport`** (Partner 2 implements `CrisisSyncClient extends AbstractClient implements ClientTransport`; Partner 3 injects it into `ResourceClientControl`):
  - `void connectToServer(String host, int port) throws IOException`
  - `void disconnect() throws IOException`
  - `boolean isConnected()`
  - `void sendRequest(ProtocolMessage message) throws IOException`
  - `void setMessageHandler(Consumer<ProtocolMessage> handler)`
  - `void setDisconnectHandler(Consumer<String> handler)`

---

## 4. Parallel Testing Strategy (Before Integration)

- **Partner 1 (DB & Concurrency):** Test `JdbcResourceDAO` and `ResourceControl` directly against local MySQL (`sql/crisissync_proto.sql`) using JUnit 5, including a 3-thread concurrent test updating equipment `101` simultaneously (assert 1 winner, 2 conflicts).
- **Partner 2 (OCSF Networking):** Run `CrisisSyncServer` with an in-memory `StubEquipmentService` and a console `ServerMonitorView`, and connect 3 `CrisisSyncClient` instances to verify `GET_EQUIPMENT`, `UPDATE_EQUIPMENT`, `BROADCAST_UPDATE`, and `CONFLICT_ERROR`.
- **Partner 3 (Client JavaFX UI):** Run `LoginUI` + `LogisticsUI` + `ResourceClientControl` with an in-memory `StubClientTransport` simulating live updates, success messages, and conflict alerts.
- **Partner 4 (Server Monitor UI & Docs):** Run `ServerMonitorUI` with mock `ClientConnectionViewData` rows and log entries, and complete `SPRINT_BACKLOG.md`, `ARCHITECTURE.md`, and PNG exports.

---

## 5. Toolchain & Packaging

- **JDK:** BellSoft Liberica **Full** JDK 25 LTS (includes JavaFX built-in).
- **IDE:** IntelliJ IDEA Ultimate (open the root `pom.xml` as a Maven project).
- **Executable JARs:** Uncomment `maven-shade-plugin` in `server/pom.xml` and `client/pom.xml` once `ServerLauncher` / `ClientLauncher` exist, then run `mvn clean package` to produce:
  - `server/target/G01_Prototype_Server.jar`
  - `client/target/G01_Prototype_Client.jar`
