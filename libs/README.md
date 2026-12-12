# External Course Libraries

- **OCSF & OCSF+** (`ocsf.*` and `il.ac.braude.ocsfplus.*`) are integrated directly as the `braude-ocsf-plus` Maven module (Java 25-ready sources from Course 61756). No external `OCSF.jar` or `braude-ocsf-plus.jar` is needed.
- **JavaFX** is bundled inside **BellSoft Liberica Full JDK 25 LTS**.
- **MySQL Connector/J** is managed automatically by Maven in `server/pom.xml` (and intentionally excluded from `client/pom.xml`).
