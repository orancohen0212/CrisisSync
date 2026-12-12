package server.control;

import java.util.List;

/** Test-only fake monitor: prints everything to the IntelliJ console. */
public class ConsoleMonitorView implements ServerMonitorView {

    @Override
    public void updateConnectedClientsTable(List<ClientConnectionViewData> rows) {
        System.out.println("---- Connected clients ----");
        // for every row: print it
        for (ClientConnectionViewData row : rows) {
            System.out.println(row);
        }
    }

    @Override
    public void appendConcurrencyLog(String entry) {
        // print the entry
        System.out.println(entry);
    }
}