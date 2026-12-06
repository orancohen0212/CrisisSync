# External Course Libraries

Place the course-provided `OCSF.jar` (from Moodle) in this folder, or add the OCSF source package (`ocsf.client`, `ocsf.server`) as a dedicated Maven module.

- **JavaFX** is already bundled inside **BellSoft Liberica Full JDK 25 LTS** — do not add separate JavaFX JARs here.
- **MySQL Connector/J** is managed automatically by Maven in `server/pom.xml` (and intentionally excluded from `client/pom.xml`).
