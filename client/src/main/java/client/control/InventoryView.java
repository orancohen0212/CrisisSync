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
     * Displays an informational or error alert dialog to the user.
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
