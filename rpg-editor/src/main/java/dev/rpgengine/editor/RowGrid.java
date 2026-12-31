package dev.rpgengine.editor;

import atlantafx.base.theme.Styles;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.GridPane;

/** One row of controls for each entry of a list, with buttons to move it up and to remove it. */
final class RowGrid extends GridPane {

  /** Makes the controls of a row. */
  @FunctionalInterface
  interface Cells<R> {

    /**
     * @param field to make the ids of the controls from
     * @param edits for new values in this row
     */
    List<Node> of(String field, R row, Edits<R> edits);
  }

  private RowGrid() {
    getStyleClass().add("level-grid");
  }

  /**
   * @param restructures for changes after which the rows are different
   */
  static <R> RowGrid of(
      String field, List<R> rows, Cells<R> cells, Edits<List<R>> edits, Edits<List<R>> restructures) {
    RowGrid grid = new RowGrid();
    for (int i = 0; i < rows.size(); i++) {
      int index = i;
      String name = field + "-" + i;
      List<Node> nodes =
          cells.of(
              name,
              rows.get(i),
              (id, change) ->
                  edits.apply(
                      id, all -> Lists.replaced(all, index, change.apply(all.get(index)))));
      grid.addRow(i, nodes.toArray(Node[]::new));
      Button up = button(name + "-up", "Up", Styles.FLAT, Styles.SMALL);
      up.setDisable(i == 0);
      up.setOnAction(_ -> restructures.apply(up.getId(), all -> Lists.movedUp(all, index)));
      Button remove = button(name + "-remove", "Remove", Styles.FLAT, Styles.DANGER, Styles.SMALL);
      remove.setOnAction(
          _ -> restructures.apply(remove.getId(), all -> Lists.without(all, index)));
      grid.addRow(i, up, remove);
    }
    return grid;
  }

  private static Button button(String id, String text, String... styles) {
    Button button = new Button(text);
    button.setId(id);
    button.getStyleClass().addAll(styles);
    return button;
  }
}
