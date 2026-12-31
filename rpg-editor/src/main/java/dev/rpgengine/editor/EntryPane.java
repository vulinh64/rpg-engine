package dev.rpgengine.editor;

import atlantafx.base.theme.Styles;
import dev.rpgengine.core.content.GameContent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** All entries of a section on the left, and the form for the picked one on the right. */
final class EntryPane<T> extends SplitPane {

  private static final class Cell<T> extends ListCell<T> {
    private final Section<T> section;

    private Cell(Section<T> section) {
      this.section = section;
    }

    @Override
    protected void updateItem(T entry, boolean empty) {
      super.updateItem(entry, empty);
      if (empty || entry == null) {
        setGraphic(null);
        return;
      }
      Label summary = new Label(section.summary(entry));
      summary.getStyleClass().addAll(Styles.TEXT_SMALL, Styles.TEXT_MUTED);
      setGraphic(new VBox(2, new Label(section.name(entry)), summary));
    }
  }

  private final Workspace workspace;
  private final Section<T> section;
  private final EntryForm<T> form;
  private final ListView<T> list = new ListView<>();
  private final TextField search = new TextField();
  private String picked;

  /** Set while the list is filled, when its selection means nothing. */
  private boolean filling;

  EntryPane(Workspace workspace, Section<T> section, EntryForm<T> form) {
    this.workspace = workspace;
    this.section = section;
    this.form = form;
    search.setPromptText("Search");
    search.setId("search");
    search.textProperty().addListener((_, _, _) -> fill());
    list.setId("entries");
    list.setCellFactory(_ -> new Cell<>(section));
    list.getSelectionModel()
        .selectedItemProperty()
        .addListener(
            (_, _, entry) -> {
              if (!filling && entry != null) {
                picked = section.id(entry);
                form.show(entry);
              }
            });
    form.onEdit(this::replace);
    VBox.setVgrow(list, Priority.ALWAYS);
    VBox left = new VBox(10, search, list, buttons());
    left.getStyleClass().add("entries");
    setResizableWithParent(left, false);
    getItems().addAll(left, form);
    setDividerPositions(0.26);
    workspace.onChange(this::refresh);
    entries().stream().findFirst().map(section::id).ifPresent(id -> picked = id);
    refresh();
  }

  /** Other sections may have changed what there is to choose here. */
  void appear() {
    form.rebuild();
  }

  void create(String name) {
    String id = section.newId(workspace.getContent(), name);
    add(section.create(id, name), id);
  }

  void copy(String name) {
    T original = current();
    if (original != null) {
      String id = section.newId(workspace.getContent(), name);
      add(section.copy(original, id, name), id);
    }
  }

  /** Removes the picked entry unless something needs it; returns what does. */
  List<String> delete() {
    List<T> entries = new ArrayList<>(entries());
    int index = entries.indexOf(current());
    if (index < 0) {
      return List.of();
    }
    GameContent without = changed(all -> all.remove(index));
    List<String> broken = workspace.brokenBy(without);
    if (broken.isEmpty()) {
      entries.remove(index);
      picked = entries.isEmpty() ? null : section.id(entries.get(Math.max(0, index - 1)));
      workspace.change("delete", without);
    }
    return broken;
  }

  private HBox buttons() {
    Button add = new Button("Add");
    add.setId("add");
    add.getStyleClass().add(Styles.ACCENT);
    add.setOnAction(_ -> Dialogs.name("New " + section.noun(), "").ifPresent(this::create));
    Button copy = new Button("Copy");
    copy.setId("copy");
    copy.setOnAction(
        _ -> {
          T entry = current();
          if (entry != null) {
            Dialogs.name("Copy of " + section.name(entry), section.name(entry) + " copy")
                .ifPresent(this::copy);
          }
        });
    Button delete = new Button("Delete");
    delete.setId("delete");
    delete.setOnAction(
        _ -> {
          List<String> broken = delete();
          if (!broken.isEmpty()) {
            Dialogs.error("Still in use", broken);
          }
        });
    return new HBox(8, add, copy, delete);
  }

  private void refresh() {
    fill();
    form.show(current());
  }

  private void fill() {
    String wanted = search.getText().toLowerCase(Locale.ROOT).strip();
    List<T> shown =
        entries().stream()
            .filter(
                entry ->
                    String.valueOf(section.name(entry)).toLowerCase(Locale.ROOT).contains(wanted)
                        || section.id(entry).contains(wanted))
            .toList();
    filling = true;
    if (!list.getItems().equals(shown)) {
      list.getItems().setAll(shown);
    }
    T current = current();
    if (current != null && shown.contains(current)) {
      if (!current.equals(list.getSelectionModel().getSelectedItem())) {
        list.getSelectionModel().clearAndSelect(shown.indexOf(current));
        list.scrollTo(current);
      }
    } else {
      list.getSelectionModel().clearSelection();
    }
    filling = false;
  }

  private void add(T entry, String id) {
    search.clear();
    picked = id;
    workspace.change("add", changed(all -> all.add(entry)));
  }

  private void replace(String field, T entry) {
    String id = section.id(entry);
    workspace.change(
        section.noun() + "/" + id + "/" + field,
        changed(all -> all.replaceAll(each -> section.id(each).equals(id) ? entry : each)));
  }

  private GameContent changed(Consumer<List<T>> change) {
    List<T> entries = new ArrayList<>(entries());
    change.accept(entries);
    return section.with(workspace.getContent(), entries);
  }

  private List<T> entries() {
    return section.entries(workspace.getContent());
  }

  private T current() {
    return entries().stream()
        .filter(entry -> section.id(entry).equals(picked))
        .findFirst()
        .orElse(null);
  }
}
