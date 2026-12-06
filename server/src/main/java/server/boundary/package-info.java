/**
 * Server boundary layer (JavaFX).
 * Partner 4 implements {@code ServerMonitorUI} (implementing {@link server.control.ServerMonitorView})
 * and the server application launcher in this package.
 *
 * <p>Layering rule (PackageDiagram.puml): classes in this package depend only on
 * {@code server.control} and {@code javafx} — never on {@code server.dao}, {@code jdbc}, or {@code client.*}.
 */
package server.boundary;
