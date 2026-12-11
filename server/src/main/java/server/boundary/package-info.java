/**
 * Server boundary layer (JavaFX).
 * Partner 4 implements {@code ServerMonitorUI} (implementing {@link server.control.ServerMonitorView})
 * and the server application launcher ({@code ServerLauncher}) in this package.
 *
 * <p>Layering rule (PackageDiagram.puml): classes in this package depend only on
 * {@code server.control} and {@code javafx} — never on {@code jdbc} or {@code client.*}.
 * The single exception is {@code ServerLauncher}, the composition root ({@code main} entry point), which
 * constructs {@code server.dao.DBConnection} and {@code server.dao.JdbcResourceDAO} once at start-up and hands
 * them to {@code server.control.ResourceControl}; no screen class uses {@code server.dao}.
 */
package server.boundary;
