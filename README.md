# CrisisSync - Assignment 2 Distributed Prototype

One OCSF+ server and up to three JavaFX client stations that share the `Equipment` table of the
`crisissync_proto` MySQL database. Concurrent updates use optimistic locking (`version` column):
one station wins, the others get a Conflict alert, and every screen refreshes live from server pushes.

See `ARCHITECTURE.md` for the design and `SPRINT_BACKLOG.md` for the SCRUM plan.

## Build & Run

### Requirements
| Tool | Version | Notes |
| --- | --- | --- |
| JDK | **BellSoft Liberica Full JDK 25** | The *Full* edition includes JavaFX. Neither JAR bundles JavaFX. |
| Maven | 3.9+ | Only to build. IntelliJ IDEA's bundled Maven works too. |
| MySQL | 8.x | Server computer only. |

Check the JDK with `java -version` (it must print `25` and `BellSoft`).

### 1. Create the database (server computer, once)
Run `sql/crisissync_proto.sql` in MySQL Workbench. It creates `crisissync_proto` and the five equipment rows.

### 2. Build both JARs
From the repository root:

```
mvn clean package
```

Output (each is a standalone executable JAR made by `maven-shade-plugin`):

| JAR | Contains | Main class |
| --- | --- | --- |
| `server/target/G01_Prototype_Server.jar` | server code, `common`, OCSF+ (`braude-ocsf-plus`), MySQL Connector/J | `server.boundary.ServerLauncher` |
| `client/target/G01_Prototype_Client.jar` | client code, `common`, OCSF+ (`braude-ocsf-plus`); no JDBC driver | `client.boundary.ClientLauncher` |

The group code in the file names comes from `<group.code>` in the root `pom.xml`.

### 3. Start the server
```
java -jar G01_Prototype_Server.jar
```
1. In the setup window enter the listening port (default `5555`) and the MySQL URL, user and password.
   The database credentials exist only on the server; clients never see them.
2. Click **Start Server**. The server checks the MySQL connection first and shows the error if it fails
   (wrong password, MySQL not running, port already in use).
3. The **Server Monitor** opens. Its first log lines list this computer's IP addresses: give one of them to
   the client stations. If clients on other computers cannot connect, allow Java (or the port) through the
   Windows firewall on the server computer.

The monitor shows every station that connected  (Client ID, IP, Host Name, CONNECTED / DISCONNECTED) and a
timestamped log of every request, SELECT, UPDATE winner and conflict.

### 4. Start each client station
```
java -jar G01_Prototype_Client.jar
```
1. Enter the server IP and port shown in the server log (nothing is hardcoded) and click **Connect**.
2. The equipment table loads. Select a row, choose a status and a station number, and click **Update Equipment**.
3. If the server stops, the station returns to the connection screen with an error and can reconnect.

Closing a client window disconnects it cleanly; the server monitor marks it DISCONNECTED at once.

### Run from IntelliJ IDEA (development)
Open the root `pom.xml` as a project, set the project SDK to Liberica Full JDK 25, then run
`server.boundary.ServerLauncher` and `client.boundary.ClientLauncher` (each has a `main` method).

### Tests
```
mvn test
```
Tests that need a live MySQL database are skipped when it is not available.

### Submission package
`G01_Assignment2.zip` holds exactly five files in its root folder, with no sub-folders:

| File | Where it comes from |
| :--- | :--- |
| `G01_Assignment2.vpp` | the Visual Paradigm 18.1 model (`G1_Assignment2.vpp` in this repository, renamed to the two-digit group code) |
| `SPRINT_BACKLOG.md` | repository root |
| `ARCHITECTURE.md` | repository root |
| `G01_Prototype_Server.jar` | `server/target/` after `mvn clean package` |
| `G01_Prototype_Client.jar` | `client/target/` after `mvn clean package` |
