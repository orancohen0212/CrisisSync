package client.boundary;

import javafx.application.Platform;
import javafx.scene.control.Alert;

/**
 * Abstract base class for JavaFX client screens.
 * Matches JavaFxView in ClassDiagram.puml.
 *
 * <p>Layering rule (PackageDiagram.puml): classes in {@code client.boundary} depend only on
 * {@code client.control}, {@code common.enums}, and {@code javafx} — never on
 * {@code common.entity}, {@code common.protocol}, {@code ocsf}, or {@code server.*}.
 */
public abstract class JavaFxView {

    protected String stageTitle;

    protected JavaFxView(String stageTitle) {
        this.stageTitle = stageTitle;
    }

    public String getStageTitle() {
        return stageTitle;
    }

    /**
     * Shows a JavaFX alert dialog safely on the JavaFX Application Thread.
     */
    public void showAlert(String title, String message, boolean isError) {
        Runnable display = () -> {
            Alert alert = new Alert(isError ? Alert.AlertType.ERROR : Alert.AlertType.INFORMATION);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
        };
        if (Platform.isFxApplicationThread()) {
            display.run();
        } else {
            Platform.runLater(display);
        }
    }

    public abstract void refreshView();
}
