package client.control;

import il.ac.braude.ocsfplus.server.EnhancedServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link CrisisSyncClient#connectToServer(String, int)} against real sockets on this computer.
 */
class CrisisSyncClientTest {

    private static final long SHORT_TIMEOUT_MILLIS = 500;

    @Test
    void rejectsBlankHostAndPortOutOfRange() {
        CrisisSyncClient client = new CrisisSyncClient();
        assertThrows(IllegalArgumentException.class, () -> client.connectToServer("  ", 5555));
        assertThrows(IllegalArgumentException.class, () -> client.connectToServer("127.0.0.1", 0));
        assertThrows(IllegalArgumentException.class, () -> client.connectToServer("127.0.0.1", 65536));
    }

    @Test
    void closedPortFailsWithIOException() throws Exception {
        int port;
        try (ServerSocket probe = new ServerSocket(0)) {
            port = probe.getLocalPort();
        }
        CrisisSyncClient client = new CrisisSyncClient(SHORT_TIMEOUT_MILLIS);
        assertThrows(IOException.class, () -> client.connectToServer("127.0.0.1", port));
        assertFalse(client.isConnected());
    }

    /** A port that accepts the TCP connection but never answers used to leave the station on "Connecting..." forever. */
    @Test
    void silentServerTimesOutInsteadOfHangingForever() throws Exception {
        try (ServerSocket silent = new ServerSocket(0)) {
            List<Socket> accepted = new CopyOnWriteArrayList<>();
            Thread acceptor = new Thread(() -> {
                try {
                    accepted.add(silent.accept()); // accept, then never write the OCSF stream header
                } catch (IOException ignored) {
                    // socket closed at the end of the test
                }
            });
            acceptor.setDaemon(true);
            acceptor.start();

            CrisisSyncClient client = new CrisisSyncClient(SHORT_TIMEOUT_MILLIS);
            List<String> disconnects = new CopyOnWriteArrayList<>();
            client.setOnDisconnected(disconnects::add);

            long start = System.nanoTime();
            IOException error = assertThrows(IOException.class,
                    () -> client.connectToServer("127.0.0.1", silent.getLocalPort()));
            long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

            assertTrue(error.getMessage().contains("did not answer"), error.getMessage());
            assertTrue(elapsedMillis < SHORT_TIMEOUT_MILLIS + 3_000, "took " + elapsedMillis + " ms");
            assertFalse(client.isConnected());
            assertTrue(disconnects.isEmpty(), "a failed connect is not a lost session: " + disconnects);
            for (Socket socket : accepted) {
                socket.close();
            }
        }
    }

    @Test
    void workingConnectionStaysOpenAfterTheTimeoutPasses() throws Exception {
        int port;
        try (ServerSocket probe = new ServerSocket(0)) {
            port = probe.getLocalPort();
        }
        EnhancedServer server = new EnhancedServer(port) { };
        server.listen();
        CrisisSyncClient client = new CrisisSyncClient(SHORT_TIMEOUT_MILLIS);
        try {
            client.connectToServer("127.0.0.1", port);
            Thread.sleep(SHORT_TIMEOUT_MILLIS * 3);
            assertTrue(client.isConnected(), "the watchdog must not close a connection that completed in time");

            client.connectToServer("127.0.0.1", port); // same server again: no-op
            assertTrue(client.isConnected());
            assertThrows(IllegalStateException.class, () -> client.connectToServer("127.0.0.1", port + 1));
        } finally {
            client.disconnect();
            server.close();
        }
    }
}
