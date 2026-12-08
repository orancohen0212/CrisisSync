package client.boundary;

import client.control.FakeCrisisSyncClient;
import client.control.ResourceClientControl;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Interactive local JavaFX preview harness using {@link FakeCrisisSyncClient}
 * and an in-memory 5-row equipment store matching {@code sql/crisissync_proto.sql}.
 *
 * <p>For local UI verification by Partner 3 before Partner 4 completes {@code ClientLauncher}.
 */
public class ClientUiPreviewApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        FakeCrisisSyncClient.InMemoryEquipmentStore store = new FakeCrisisSyncClient.InMemoryEquipmentStore();
        FakeCrisisSyncClient fakeClient = new FakeCrisisSyncClient(store);
        ResourceClientControl control = new ResourceClientControl(fakeClient);
        fakeClient.setResourceClientControl(control);

        LogisticsUI logisticsUI = new LogisticsUI(control);
        control.setInventoryView(logisticsUI);

        LoginUI loginUI = new LoginUI(fakeClient, () -> {
            logisticsUI.showOnStage(primaryStage);
            control.fetchAllEquipment();
        });
        loginUI.showOnStage(primaryStage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
