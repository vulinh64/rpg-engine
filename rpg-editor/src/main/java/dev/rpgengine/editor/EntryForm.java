package dev.rpgengine.editor;

import dev.rpgengine.core.content.GameContent;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;

/** The controls for one entry. */
abstract class EntryForm<T> extends ScrollPane {

  private final VBox controls = new VBox(18);
  private final Supplier<GameContent> content;
  private BiConsumer<String, T> onEdit = (_, _) -> {};
  private T entry;

  EntryForm(Supplier<GameContent> content) {
    this.content = content;
    controls.setPadding(new Insets(20));
    setContent(controls);
    setFitToWidth(true);
  }

  void onEdit(BiConsumer<String, T> listener) {
    onEdit = listener;
  }

  /** Shows an entry, or nothing if it is null. Keeps the controls if it is what they show. */
  void show(T shown) {
    if (shown == null || !shown.equals(entry)) {
      entry = shown;
      rebuild();
    }
  }

  /** Makes the controls anew and puts the cursor back where it was. */
  void rebuild() {
    Node focused = getScene() == null ? null : getScene().getFocusOwner();
    String focus = focused == null ? null : focused.getId();
    controls
        .getChildren()
        .setAll(entry == null ? List.of(new Label("Pick something on the left.")) : build(entry));
    Node again = focus == null ? null : controls.lookup("#" + focus);
    if (again != null) {
      again.requestFocus();
    }
  }

  protected abstract List<Node> build(T entry);

  protected GameContent game() {
    return content.get();
  }

  /** The entry with all edits so far. */
  protected T entry() {
    return entry;
  }

  protected void edit(String field, UnaryOperator<T> change) {
    entry = change.apply(entry);
    onEdit.accept(field, entry);
  }

  /** An edit after which the form needs other controls. */
  protected void restructure(String field, UnaryOperator<T> change) {
    edit(field, change);
    // Later, because the control that caused it is still busy with its own event.
    Platform.runLater(this::rebuild);
  }
}
