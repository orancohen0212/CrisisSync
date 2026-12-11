package server.boundary;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import server.control.CrisisSyncServer;
import server.control.ResourceControl;
import server.dao.DBConnection;
import server.dao.JdbcResourceDAO;

import java.io.IOException;
import java.net.BindException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Entry point of the CrisisSync server ({@code G01_Prototype_Server.jar}).
 *
 * <p>Shows a short setup screen (TCP port and MySQL connection details - the database credentials exist only on
 * the server), checks that MySQL is reachable, then wires the server and switches to {@link ServerMonitorUI}:
 * <pre>
 *   DBConnection -&gt; JdbcResourceDAO -&gt; ResourceControl -&gt; CrisisSyncServer(port, resourceControl, monitorView)
 *                                                                              |
 *                                                                ServerMonitorUI (ServerMonitorView)
 * </pre>
 *
 * <p>Layering note: this class is the server's composition root (the {@code main} entry point). It is the only
 * class in {@code server.boundary} that touches {@code server.dao}, and only to construct the JDBC objects once at
 * start-up; {@link ServerMonitorUI} itself depends only on {@code server.control} and {@code javafx}.
 *
 * <p>Owned by Partner 4.
 */
public class ServerLauncher extends Application {

    private static final int DEFAULT_PORT = 5555;

    private CrisisSyncServer server;
    private ServerMonitorUI monitorUI;

    private TextField portField;
    private TextField dbUrlField;
    private TextField dbUserField;
    private PasswordField dbPasswordField;
    private Button startButton;
    private Label statusLabel;

    @Override
    public void start(Stage primaryStage) {
        primaryStage.setTitle("CrisisSync Server - Setup");
        primaryStage.setScene(new Scene(buildSetupScreen(primaryStage), 560, 420));
        primaryStage.centerOnScreen();
        primaryStage.show();
    }

    /**
     * Called by JavaFX when the window is closed: closes the server socket and every client connection,
     * then ends the JVM (the OCSF listener thread is not a daemon thread).
     */
    @Override
    public void stop() {
        if (server != null) {
            try {
                server.close();
            } catch (IOException ex) {
                System.err.println("[SERVER] Error while closing the server: " + ex.getMessage());
            }
        }
        System.exit(0);
    }

    private BorderPane buildSetupScreen(Stage stage) {
        // defaults come from DBConnection (system properties / environment variables, else localhost root)
        DBConnection defaults = new DBConnection();

        portField = new TextField(String.valueOf(DEFAULT_PORT));
        dbUrlField = new TextField(defaults.getUrl());
        dbUserField = new TextField(defaults.getUsername());
        dbPasswordField = new PasswordField();
        dbPasswordField.setPromptText("MySQL password");

        startButton = new Button("Start Server");
        startButton.setDefaultButton(true);
        startButton.setMaxWidth(Double.MAX_VALUE);
        startButton.setStyle(
                "-fx-background-color: #1d4ed8; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 9 16;");
        startButton.setOnAction(event -> onStartClicked(stage));

        statusLabel = new Label();
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(Double.MAX_VALUE);

        Label titleLabel = new Label("CrisisSync Server");
        titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #0f172a;");

        VBox form = new VBox(8,
                titleLabel,
                boldLabel("Listening Port"), portField,
                boldLabel("MySQL JDBC URL"), dbUrlField,
                boldLabel("MySQL User"), dbUserField,
                boldLabel("MySQL Password"), dbPasswordField,
                startButton,
                statusLabel);
        form.setPadding(new Insets(20));

        BorderPane pane = new BorderPane(form);
        pane.setStyle("-fx-background-color: #f1f5f9;");
        return pane;
    }

    private void onStartClicked(Stage stage) {
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException ex) {
            showStatus("Port must be a whole number between 1 and 65535.", true);
            return;
        }
        if (port < 1 || port > 65535) {
            showStatus("Port must be between 1 and 65535.", true);
            return;
        }
        String url = dbUrlField.getText().trim();
        String user = dbUserField.getText().trim();
        if (url.isEmpty() || user.isEmpty()) {
            showStatus("Please fill in the MySQL JDBC URL and user.", true);
            return;
        }
        String password = dbPasswordField.getText();

        setInputsDisabled(true);
        showStatus("Checking the database connection and starting the server...", false);

        // JavaFX controls are built on the JavaFX Application Thread; JDBC and socket calls block, so they run
        // on a background thread
        ServerMonitorUI monitor = new ServerMonitorUI();
        Thread starter = new Thread(() -> startServer(stage, monitor, port, url, user, password),
                "CrisisSync-ServerStart");
        starter.setDaemon(true);
        starter.start();
    }

    private void startServer(Stage stage, ServerMonitorUI monitor, int port, String url, String user,
                             String password) {
        DBConnection dbConnection = new DBConnection(url, user, password);
        try (Connection ignored = dbConnection.getConnection()) {
            // connection opened and closed only to fail fast on wrong credentials / MySQL not running
        } catch (SQLException ex) {
            failStart("Cannot connect to MySQL: " + ex.getMessage());
            return;
        }

        ResourceControl resourceControl = new ResourceControl(new JdbcResourceDAO(dbConnection));
        CrisisSyncServer crisisSyncServer = new CrisisSyncServer(port, resourceControl, monitor);
        try {
            crisisSyncServer.listen();
        } catch (BindException ex) {
            failStart("Port " + port + " is already in use. Close the other server or choose another port.");
            return;
        } catch (IOException ex) {
            failStart("Cannot listen on port " + port + ": " + ex.getMessage());
            return;
        }

        Platform.runLater(() -> {
            server = crisisSyncServer;
            monitorUI = monitor;
            stage.setTitle("CrisisSync Server Monitor - port " + port);
            stage.setScene(new Scene(monitorUI.getRoot(), 900, 640));
            stage.centerOnScreen();
        });
        monitor.appendConcurrencyLog("Server started - listening on port " + port);
        monitor.appendConcurrencyLog("Clients connect to: " + String.join(", ", localIpv4Addresses())
                + " (port " + port + ")");
        monitor.appendConcurrencyLog("Database: " + url + " (user " + user + ")");
    }

    private void failStart(String message) {
        Platform.runLater(() -> {
            setInputsDisabled(false);
            showStatus(message, true);
        });
    }

    /**
     * Lists this computer's LAN IPv4 addresses, which the client stations type into {@code LoginUI}.
     */
    private static List<String> localIpv4Addresses() {
        List<String> addresses = new ArrayList<>();
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nic.isUp() || nic.isLoopback() || nic.isVirtual()) {
                    continue;
                }
                for (InetAddress address : Collections.list(nic.getInetAddresses())) {
                    if (address instanceof Inet4Address) {
                        addresses.add(address.getHostAddress() + " [" + nic.getDisplayName() + "]");
                    }
                }
            }
        } catch (SocketException ex) {
            System.err.println("[SERVER] Cannot list network interfaces: " + ex.getMessage());
        }
        if (addresses.isEmpty()) {
            addresses.add("127.0.0.1 (no network found - same computer only)");
        }
        return addresses;
    }

    private void setInputsDisabled(boolean disabled) {
        portField.setDisable(disabled);
        dbUrlField.setDisable(disabled);
        dbUserField.setDisable(disabled);
        dbPasswordField.setDisable(disabled);
        startButton.setDisable(disabled);
    }

    private void showStatus(String message, boolean isError) {
        statusLabel.setText(message);
        statusLabel.setStyle(isError
                ? "-fx-text-fill: #991b1b; -fx-background-color: #fee2e2; -fx-padding: 8 10;"
                : "-fx-text-fill: #1e293b; -fx-background-color: #e2e8f0; -fx-padding: 8 10;");
    }

    private static Label boldLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold; -fx-text-fill: #1e293b;");
        return label;
    }

    /**
     * Main method of the server JAR (Main-Class in the manifest).
     *
     * @param args not used - port and database details are entered on the setup screen
     */
    public static void main(String[] args) {
        launch(args);
    }
}
