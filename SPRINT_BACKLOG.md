# CrisisSync — Sprint Backlog

**Group:** G01 (Group 1) · **Course:** 61756 Software Engineering Methods · **Assignment 2**

| Member | College e-mail |
| :--- | :--- |
| Lihi Elias | Lihi.Elias@e.braude.ac.il |
| Yasmin Askarov | Yasmin.Askarov@e.braude.ac.il |
| Oran Cohen | Oran.Cohen@e.braude.ac.il |
| Amit Asaf | Amit.Asaf@e.braude.ac.il |

## 1. Roles & Responsibilities

| Role | Member |
| :--- | :--- |
| Product Owner | TODO |
| Scrum Master | TODO |

| Member | Area of responsibility |
| :--- | :--- |
| Lihi Elias | Server database, JDBC and concurrency control (`DBConnection`, `JdbcResourceDAO`, `ResourceControl`, optimistic locking) |
| Yasmin Askarov | OCSF+ server and broadcast logic (`CrisisSyncServer`), Visual Paradigm model |
| Oran Cohen | Client JavaFX UI and client control (`LoginUI`, `LogisticsUI`, `ResourceClientControl`), OCSF+ migration of `common` and the UML |
| Amit Asaf | OCSF+ client connection, server monitor UI, launchers and JAR packaging (`CrisisSyncClient`, `ServerMonitorUI`, `ServerLauncher`, `ClientLauncher`), Scrum documentation |

Status values: **Done**, **Carried over** (moved to the next sprint), **In progress** (current sprint, set to Done or Carried over when the sprint ends).

## 2. Product Backlog (up to Assignment 3)

Items are derived from the use cases and requirements in `REQUIREMENTS.md` (Assignment 1). Estimates are in hours.

| ID | Backlog item | Source | Estimate (h) | Target |
| :--- | :--- | :--- | :---: | :--- |
| PB-01 | Activity diagrams for the two business processes (reservation/release, SLA report) | Part A | 8 | Assignment 2 |
| PB-02 | ECB class diagram with OCSF+, JavaFX, JDBC layers and a design pattern (Strategy + Simple Factory) | Part A | 14 | Assignment 2 |
| PB-03 | ECB sequence diagrams (reservation with race condition, SLA reports) | Part A | 10 | Assignment 2 |
| PB-04 | Package diagram (layered architecture, no cyclic dependencies) | Part A | 4 | Assignment 2 |
| PB-05 | Prototype database `crisissync_proto` with the `Equipment` table and `version` column | Part B | 2 | Assignment 2 |
| PB-06 | Server DAO with `PreparedStatement` and optimistic locking (`WHERE equipment_id=? AND version=?`) | Part B, NFR1.2 | 8 | Assignment 2 |
| PB-07 | OCSF+ server: request handlers, winner broadcast, conflict reply, connection tracking | Part B, NFR1.3 | 12 | Assignment 2 |
| PB-08 | Server monitor UI: connected-clients table and concurrency/audit log | Part B | 6 | Assignment 2 |
| PB-09 | Client UI: dynamic IP/port login, equipment table, update form, success/conflict feedback, live refresh | Part B | 12 | Assignment 2 |
| PB-10 | Client OCSF+ connection and disconnect handling | Part B | 5 | Assignment 2 |
| PB-11 | Two runnable JARs (`G01_Prototype_Server.jar`, `G01_Prototype_Client.jar`) on Liberica Full JDK 25 | Part B | 5 | Assignment 2 |
| PB-12 | Four-computer race-condition test (1 server + 3 clients) | Part B, NFR1.2 | 4 | Assignment 2 |
| PB-13 | `ARCHITECTURE.md`, `SPRINT_BACKLOG.md`, `README.md`, GitHub repository and `.gitignore` | Part C | 8 | Assignment 2 |
| PB-14 | Full database schema: events, tasks, task dependencies, resources, resource packages, users, audit log | All UCs | 10 | Assignment 3 |
| PB-15 | User sign-in, sessions and role checks (Dispatcher, Field Commander, System Administrator, Logistics Officer, Field Crew) | NFR1.4, TEST-07 | 12 | Assignment 3 |
| PB-16 | Audit log of every rejected (unauthorized) request | NFR1.4, TEST-07 | 4 | Assignment 3 |
| PB-17 | Event and task management with task states (Blocked, Ready, Active, Completed) and prerequisites | FR1.1, FR1.2, TEST-02 | 14 | Assignment 3 |
| PB-18 | Manual reservation of a whole resource package in one transaction (all-or-nothing) | FR1.1, FR1.3, TEST-01, TEST-03 | 12 | Assignment 3 |
| PB-19 | Concurrency control for package reservation: one winner out of 50 competing requests | NFR1.2, TEST-05 | 8 | Assignment 3 |
| PB-20 | Task completion report by the assigned Field Commander: release resources and unblock dependent tasks | FR1.2, TEST-02 | 8 | Assignment 3 |
| PB-21 | Server push of task and resource status changes to relevant stations (no polling) | NFR1.3, TEST-06 | 8 | Assignment 3 |
| PB-22 | Dispatcher station UI: ready tasks, packages, reserve action, conflict display | FR1.1, FR1.3 | 12 | Assignment 3 |
| PB-23 | Field Commander station UI: active tasks and completion report | FR1.2 | 6 | Assignment 3 |
| PB-24 | SLA metric: average time from event opening to closure of its last task, grouped by event type, 1-second accuracy | FR2.3, NFR2.2, TEST-08, TEST-12 | 10 | Assignment 3 |
| PB-25 | On-demand SLA report for a selected past month | FR2.2, TEST-10 | 6 | Assignment 3 |
| PB-26 | Automatic month-end report trigger, including recovery of a run missed during server downtime | FR2.1, NFR2.4, TEST-09, TEST-14 | 8 | Assignment 3 |
| PB-27 | System Administrator report UI: select month, generate, open report | NFR2.3, TEST-13 | 6 | Assignment 3 |
| PB-28 | Performance tests: 20 concurrent Dispatchers within 2 s; report of 5,000 events / 50,000 tasks within 30 s | NFR1.1, NFR2.1, TEST-04, TEST-11 | 10 | Assignment 3 |
| PB-29 | Acceptance test suite TEST-01 to TEST-14 | RTM | 12 | Assignment 3 |
| PB-30 | Final integration, documentation and submission | — | 8 | Assignment 3 |

## 3. Sprint Backlog

### Sprint 1 — 20.11 to 26.11

**Sprint Goal:** Model the two business processes as activity diagrams and define the ECB layered architecture.

| Task | PB | Owner | Estimate (h) | Status |
| :--- | :---: | :--- | :---: | :--- |
| Activity diagram 1: reserve a resource package and release it on completion | PB-01 | Yasmin Askarov | 4 | Done |
| Activity diagram 2: generate and view the SLA report | PB-01 | Yasmin Askarov | 4 | Done |
| Package diagram: client/server layers and their dependencies | PB-04 | Team | 4 | Done |
| Agree on the ECB split (boundary / control / entity) for client and server | PB-02 | Team | 3 | Done |

### Sprint 2 — 27.11 to 3.12

**Sprint Goal:** Complete the ECB class diagram with a design pattern and the two sequence diagrams.

| Task | PB | Owner | Estimate (h) | Status |
| :--- | :---: | :--- | :---: | :--- |
| ECB class diagram with OCSF, JavaFX and JDBC layers | PB-02 | Yasmin Askarov | 8 | Done |
| Design pattern in the model (Strategy + Simple Factory) with a visible note | PB-02 | Team | 3 | Done |
| Sequence diagram 1: reservation, race condition, cancellation, completion | PB-03 | Team | 6 | Done |
| Sequence diagram 2: SLA report generation and viewing | PB-03 | Team | 4 | Done |
| Import the diagrams into Visual Paradigm 18.1 (`G1_Assignment2.vpp`) | PB-02 | Lihi Elias | 3 | Done |

### Sprint 3 — 4.12 to 10.12

**Sprint Goal:** Set up MySQL, build the OCSF+ server and prevent the race condition with optimistic locking.

| Task | PB | Owner | Estimate (h) | Status |
| :--- | :---: | :--- | :---: | :--- |
| Team contract, multi-module Maven skeleton, SQL script and `.gitignore` | PB-05, PB-13 | Oran Cohen | 3 | Done |
| Align code names with the class diagram and add starting skeletons | PB-02 | Yasmin Askarov | 2 | Done |
| `DBConnection`, `JdbcResourceDAO` with optimistic locking, `ResourceControl` | PB-06 | Lihi Elias | 8 | Done |
| Concurrency tests (3 threads update item 101: 1 winner, 2 conflicts) | PB-06, PB-12 | Lihi Elias | 3 | Done |
| Replace the `ocsf` module with `braude-ocsf-plus`; migrate `common` and the UML | PB-02, PB-07 | Oran Cohen | 6 | Done |
| Update the Visual Paradigm model to the OCSF+ UML | PB-02 | Yasmin Askarov | 3 | Done |
| `CrisisSyncServer`: handlers, broadcast, conflict, connect/disconnect (first version on `AbstractServer`) | PB-07 | Yasmin Askarov | 10 | Done |
| Client UI and control (`LoginUI`, `LogisticsUI`, `ResourceClientControl`) with tests | PB-09 | Oran Cohen | 12 | Done |
| `CrisisSyncClient.connectToServer`, `ServerMonitorUI`, launchers | PB-08, PB-10 | Amit Asaf | 8 | Carried over |
| Integration day: connect the four parts and build the JARs | PB-11 | Team | 4 | Carried over |

### Sprint 4 — 11.12 to 17.12

**Sprint Goal:** Finish the JavaFX clients and server monitor with OCSF+ broadcast, pass the four-computer test and submit Assignment 2.

| Task | PB | Owner | Estimate (h) | Status |
| :--- | :---: | :--- | :---: | :--- |
| `CrisisSyncClient.connectToServer`, `ClientLauncher`, `ServerMonitorUI`, `ServerLauncher` | PB-08, PB-10 | Amit Asaf | 8 | Done |
| maven-shade packaging of both JARs and README Build & Run | PB-11, PB-13 | Amit Asaf | 4 | Done |
| Client threading, push sync and timeout hardening | PB-09 | Oran Cohen | 4 | Done |
| Migrate `CrisisSyncServer` to `EnhancedServer` / `MessageEnvelope` | PB-07 | Yasmin Askarov | 5 | In progress |
| Integration of all parts and build of the final JARs | PB-11 | Team | 4 | In progress |
| Four-computer rehearsal of the defense scenario (14.12) | PB-12 | Team | 4 | In progress |
| Export PNG images of the six diagrams and embed them in `ARCHITECTURE.md` | PB-13 | Oran Cohen | 3 | In progress |
| Design pattern section of `ARCHITECTURE.md` | PB-13 | Yasmin Askarov | 2 | In progress |
| `ARCHITECTURE.md` database section and `SPRINT_BACKLOG.md` | PB-13 | Lihi Elias, Amit Asaf | 4 | Done |
| Mutual code walkthrough before the defense (15–16.12) | PB-13 | Team | 4 | In progress |
| Build `G01_Assignment2.zip` (5 files) and submit on Moodle | PB-13 | Team | 1 | In progress |
