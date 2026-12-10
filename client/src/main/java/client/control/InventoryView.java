package client.control;

import java.util.List;

/**
 * Dependency Inversion view interface declared in {@code client.control} and implemented by
 * {@code LogisticsUI} in {@code client.boundary}.
 * Matches InventoryView in ClassDiagram.puml.
 */
public interface InventoryView {

    /**
     * Triggers a UI redraw / refresh of the screen.
     */
    void refreshView();

    /**
     * Displays feedback to the user.
     *
     * <p>Prototype convention used by {@code ResourceClientControl}:
     * <ul>
     *   <li>Successful update: {@code showAlert("Success", message, false)} -
     *       {@code LogisticsUI} shows it as a green confirmation label.</li>
     *   <li>Race Condition conflict: {@code showAlert("Conflict", message, true)} -
     *       {@code LogisticsUI} shows a Conflict Alert dialog.</li>
     * </ul>
     * Implementations must run UI changes on the JavaFX Application Thread ({@code Platform.runLater}).
     *
     * @param title   dialog title
     * @param message alert body text
     * @param isError {@code true} for error style, {@code false} for informational style
     */
    void showAlert(String title, String message, boolean isError);

    /**
     * Replaces the JavaFX {@code TableView} contents with the latest equipment rows.
     * Must run on the JavaFX Application Thread ({@code Platform.runLater}).
     *
     * @param rows boundary-safe equipment rows
     */
    void displayEquipmentTable(List<EquipmentRowViewData> rows);
}
