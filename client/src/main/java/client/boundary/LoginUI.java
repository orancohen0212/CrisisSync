package client.boundary;

import client.control.CrisisSyncClient;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Objects;

/**
 * JavaFX connection screen for entering the CrisisSync server IP and TCP port.
 * Matches LoginUI in ClassDiagram.puml (Assignment 2 prototype subset).
 *
 * <p>Layering rule (PackageDiagram.puml): depends only on {@code client.control}
 * and {@code javafx} — never on {@code common.entity}, {@code common.protocol},
 * {@code ocsfplus}, {@code ocsf}, or {@code server.*}. Server address is never hardcoded.
 */
public class LoginUI extends JavaFxView {

    private final CrisisSyncClient client;
    private final Runnable onConnected;

    private String serverIp;
    private int serverPort;

    private final BorderPane root;
    private final TextField ipField;
    private final TextField portField;
    private final Button connectButton;
    private final Label statusLabel;

    public LoginUI(CrisisSyncClient client, Runnable onConnected) {
        super("CrisisSync - Server Connection");
        this.client = Objects.requireNonNull(client, "client must not be null");
        this.onConnected = Objects.requireNonNull(onConnected, "onConnected must not be null");

        this.ipField = new TextField();
        this.ipField.setPromptText("Enter server IP (e.g. 10.0.0.5)");

        this.portField = new TextField();
        this.portField.setPromptText("Enter server port (e.g. 5555)");

        this.connectButton = new Button("Connect");
        this.connectButton.setMaxWidth(Double.MAX_VALUE);
        this.connectButton.setDefaultButton(true);
        this.connectButton.setStyle(
                "-fx-background-color: #1d4ed8; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 9 16;");

        this.statusLabel = new Label();
        this.statusLabel.setWrapText(true);
        this.statusLabel.setMaxWidth(Double.MAX_VALUE);
        this.statusLabel.setVisible(false);
        this.statusLabel.setManaged(false);

        this.connectButton.setOnAction(event -> onConnectClicked());
        this.ipField.setOnAction(event -> onConnectClicked());
        this.portField.setOnAction(event -> onConnectClicked());

        Label titleLabel = new Label("CrisisSync Station");
        titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        Label subtitleLabel = new Label("Connect to the central CrisisSync OCSF server");
        subtitleLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #475569;");

        Label ipLabel = new Label("Server IP / Hostname");
        ipLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #1e293b;");

        Label portLabel = new Label("Server Port");
        portLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #1e293b;");

        VBox card = new VBox(10,
                titleLabel,
                subtitleLabel,
                ipLabel,
                ipField,
                portLabel,
                portField,
                connectButton,
                statusLabel);
        card.setMaxWidth(380);
        card.setPadding(new Insets(24));
        card.setStyle(
                "-fx-background-color: white; -fx-background-radius: 8; "
                        + "-fx-border-color: #cbd5e1; -fx-border-radius: 8;");

        this.root = new BorderPane(card);
        this.root.setPadding(new Insets(24));
        this.root.setStyle("-fx-background-color: #f1f5f9;");
        BorderPane.setAlignment(card, Pos.CENTER);
    }

    /**
     * Validates server IP/hostname and TCP port inputs before opening a socket.
     *
     * @param ip       raw IP/host field text
     * @param portText raw port field text
     * @return {@code null} when valid, or an error message describing what is invalid
     */
    public static String validateConnectionInputs(String ip, String portText) {
        if (ip == null || ip.trim().isEmpty()) {
            return "Please enter the server IP address or host name.";
        }
        if (portText == null || portText.trim().isEmpty()) {
            return "Please enter the server port.";
        }
        int parsedPort;
        try {
            parsedPort = Integer.parseInt(portText.trim());
        } catch (NumberFormatException e) {
            return "Port must be a valid integer between 1 and 65535.";
        }
        if (parsedPort < 1 || parsedPort > 65535) {
            return "Port must be between 1 and 65535.";
        }
        return null;
    }

    /**
     * Handles clicking Connect: validates IP &amp; port and connects on a background thread
     * so the JavaFX Application Thread remains responsive.
     */
    public void onConnectClicked() {
        if (connectButton.isDisabled()) {
            return;
        }
        String rawIp = ipField.getText();
        String rawPort = portField.getText();
        String validationError = validateConnectionInputs(rawIp, rawPort);
        if (validationError != null) {
            displayAuthError(validationError);
            return;
        }

        String targetIp = rawIp.trim();
        int targetPort = Integer.parseInt(rawPort.trim());
        this.serverIp = targetIp;
        this.serverPort = targetPort;

        setInputsDisabled(true);
        showStatus("Connecting to " + targetIp + ":" + targetPort + "...", false);

        Thread connectThread = new Thread(() -> {
            try {
                client.connectToServer(targetIp, targetPort);
                runOnFxThread(() -> {
                    setInputsDisabled(false);
                    onConnected.run();
                });
            } catch (Exception ex) {
                String details = ex.getMessage() != null && !ex.getMessage().isBlank()
                        ? ex.getMessage()
                        : ex.getClass().getSimpleName();
                displayAuthError("Connection failed (" + targetIp + ":" + targetPort + "): " + details);
            }
        }, "CrisisSync-Connect");
        connectThread.setDaemon(true);
        connectThread.start();
    }

    /**
     * Displays a connection/authentication error banner safely on the JavaFX Application Thread.
     */
    public void displayAuthError(String reason) {
        runOnFxThread(() -> {
            setInputsDisabled(false);
            showStatus(reason != null && !reason.isBlank() ? reason : "Connection failed.", true);
        });
    }

    @Override
    public void refreshView() {
        runOnFxThread(() -> {
            setInputsDisabled(false);
            statusLabel.setText("");
            statusLabel.setVisible(false);
            statusLabel.setManaged(false);
        });
    }

    public Parent getRoot() {
        return root;
    }

    public void showOnStage(Stage stage) {
        Objects.requireNonNull(stage, "stage must not be null");
        stage.setTitle(getStageTitle());
        Scene scene = root.getScene() != null ? root.getScene() : new Scene(root, 480, 340);
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();
    }

    public String getServerIp() {
        return serverIp;
    }

    public int getServerPort() {
        return serverPort;
    }

    private void setInputsDisabled(boolean disabled) {
        connectButton.setDisable(disabled);
        ipField.setDisable(disabled);
        portField.setDisable(disabled);
    }

    private void showStatus(String message, boolean isError) {
        statusLabel.setText(message);
        if (isError) {
            statusLabel.setStyle(
                    "-fx-background-color: #fee2e2; -fx-text-fill: #991b1b; "
                            + "-fx-border-color: #fca5a5; -fx-border-radius: 4; -fx-background-radius: 4; "
                            + "-fx-padding: 8 10;");
        } else {
            statusLabel.setStyle(
                    "-fx-background-color: #e2e8f0; -fx-text-fill: #1e293b; "
                            + "-fx-border-color: #cbd5e1; -fx-border-radius: 4; -fx-background-radius: 4; "
                            + "-fx-padding: 8 10;");
        }
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private static void runOnFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}
