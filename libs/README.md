# External Course Libraries

- **OCSF** (`ocsf.client.AbstractClient`, `ocsf.server.AbstractServer`, `ocsf.server.ConnectionToClient`) is already integrated directly as the `ocsf` Maven module (Java 25-ready sources from Course 61756). No external `OCSF.jar` is needed.
- **JavaFX** is bundled inside **BellSoft Liberica Full JDK 25 LTS**.
- **MySQL Connector/J** is managed automatically by Maven in `server/pom.xml` (and intentionally excluded from `client/pom.xml`).
