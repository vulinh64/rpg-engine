package dev.rpgengine.editor;

import atlantafx.base.theme.Styles;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Everything in the editor's window. */
final class EditorView extends BorderPane {

  private static final int PROBLEMS_HEIGHT = 110;

  private final Workspace workspace;
  private final Button save = new Button("Save");
  private final Button undo = new Button("Undo");
  private final Button redo = new Button("Redo");
  private final Label state = new Label();
  private final ListView<String> problems = new ListView<>();

  EditorView(Workspace workspace, Runnable saving, Runnable opening) {
    this.workspace = workspace;
    save.setId("save");
    save.getStyleClass().add(Styles.ACCENT);
    save.setOnAction(_ -> saving.run());
    undo.setId("undo");
    undo.setOnAction(_ -> workspace.undo());
    redo.setId("redo");
    redo.setOnAction(_ -> workspace.redo());
    Button open = new Button("Open folder");
    open.setOnAction(_ -> opening.run());
    Region gap = new Region();
    HBox.setHgrow(gap, Priority.ALWAYS);
    setTop(new ToolBar(save, undo, redo, gap, new Label(workspace.path().toString()), open));

    TabPane tabs =
        new TabPane(
            tab("Spells", new EntryPane<>(
                workspace, new SpellSection(), new SpellForm(workspace::getContent))),
            tab("Items", new EntryPane<>(
                workspace, new ItemSection(), new ItemForm(workspace::getContent))),
            tab("Heroes", new EntryPane<>(
                workspace, new UnitSection(true), new UnitForm(workspace::getContent, true))),
            tab("Monsters", new EntryPane<>(
                workspace, new UnitSection(false), new UnitForm(workspace::getContent, false))),
            tab("Statuses", new EntryPane<>(
                workspace, new StatusSection(), new StatusForm(workspace::getContent))));
    tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
    TrialView trial = new TrialView(workspace);
    tabs.getTabs().add(tab("Test fight", trial, trial::appear));
    setCenter(tabs);

    problems.setId("problems");
    problems.setPrefHeight(PROBLEMS_HEIGHT);
    state.setId("state");
    VBox bottom = new VBox(6, state, problems);
    bottom.getStyleClass().add("problems");
    setBottom(bottom);
    workspace.onChange(this::refresh);
    refresh();
  }

  private void refresh() {
    List<String> found = workspace.getProblems();
    save.setDisable(!workspace.isDirty() || !found.isEmpty());
    undo.setDisable(!workspace.canUndo());
    redo.setDisable(!workspace.canRedo());
    problems.getItems().setAll(found);
    problems.setVisible(!found.isEmpty());
    problems.setManaged(!found.isEmpty());
    state.setText(state(found.size()));
    state.getStyleClass().removeAll(Styles.DANGER, Styles.SUCCESS);
    state.getStyleClass().add(found.isEmpty() ? Styles.SUCCESS : Styles.DANGER);
  }

  private String state(int found) {
    if (found > 0) {
      return found + (found == 1 ? " problem" : " problems") + " to solve before saving";
    }
    return workspace.isDirty() ? "No problems. Not saved yet." : "No problems. Everything is saved.";
  }

  private static Tab tab(String title, EntryPane<?> pane) {
    return tab(title, pane, pane::appear);
  }

  private static Tab tab(String title, Node content, Runnable appear) {
    Tab tab = new Tab(title, content);
    tab.selectedProperty()
        .addListener(
            (_, _, selected) -> {
              if (Boolean.TRUE.equals(selected)) {
                appear.run();
              }
            });
    return tab;
  }
}
