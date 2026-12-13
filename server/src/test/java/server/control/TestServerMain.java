package server.control;

import java.io.IOException;

/** Test-only launcher: runs the real CrisisSyncServer with test doubles, on port 5555. */
public class TestServerMain {

    public static void main(String[] args) throws IOException {
        FakeResourceDAO dao = new FakeResourceDAO();
        ResourceControl resourceControl = new ResourceControl(dao);
        ConsoleMonitorView monitor = new ConsoleMonitorView();

        // build the real CrisisSyncServer on port 5555 with ResourceControl and a console monitor
        CrisisSyncServer server = new CrisisSyncServer(5555, resourceControl, monitor);

        // start listening for stations
        server.listen();

        System.out.println("Server is listening on port 5555...");
    }
}