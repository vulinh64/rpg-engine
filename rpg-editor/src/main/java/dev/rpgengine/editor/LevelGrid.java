package dev.rpgengine.editor;

import atlantafx.base.theme.Styles;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.AbilityPlace;
import dev.rpgengine.core.content.GameContent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.GridPane;

/** Rows with a label, something to choose, one value per level, and a button to remove the row. */
final class LevelGrid extends GridPane {

  private static final int LABEL = 0;
  private static final int CHOICE = 1;

  /** The column before the one of level 1. */
  private static final int BEFORE_LEVELS = 1;

  private final int levels;
  private int row;

  LevelGrid(int levels) {
    this.levels = levels;
    getStyleClass().add("level-grid");
  }

  void header() {
    cells("", level -> muted("Level " + level));
  }

  void cells(String label, IntFunction<Node> cell) {
    if (!label.isEmpty()) {
      add(new Label(label), LABEL, row);
    }
    for (int level = 1; level <= levels; level++) {
      add(cell.apply(level), BEFORE_LEVELS + level, row);
    }
    row++;
  }

  void numbers(
      String label, String field, List<Integer> values, int usual, Edits<List<Integer>> edits) {
    cells(label, level -> number(field, level, values, usual, edits));
  }

  /**
   * One row per ability and a button to add more.
   *
   * @param edits for new values
   * @param restructures for changes after which the rows are different
   */
  void abilities(
      String field,
      List<Ability> abilities,
      AbilityPlace place,
      GameContent content,
      Edits<List<Ability>> edits,
      Edits<List<Ability>> restructures) {
    for (int i = 0; i < abilities.size(); i++) {
      int index = i;
      ability(
          field + "-" + i,
          abilities.get(i),
          content,
          (id, change) ->
              edits.apply(id, all -> replaced(all, index, change.apply(all.get(index)))));
      Button remove = new Button("Remove");
      remove.setId(field + "-" + i + "-remove");
      remove.getStyleClass().addAll(Styles.FLAT, Styles.DANGER, Styles.SMALL);
      remove.setOnAction(
          _ -> restructures.apply(remove.getId(), all -> without(all, index)));
      add(remove, BEFORE_LEVELS + levels + 1, row);
      row++;
    }
    MenuButton add = new MenuButton("Add ability");
    add.setId(field + "-add");
    for (Class<? extends Ability> type : place.getAllowed()) {
      MenuItem item = new MenuItem(Abilities.label(type));
      item.setOnAction(
          _ ->
              restructures.apply(
                  add.getId(),
                  all -> {
                    List<Ability> more = new ArrayList<>(all);
                    more.add(Abilities.create(type, content));
                    return more;
                  }));
      add.getItems().add(item);
    }
    add(add, LABEL, row++);
  }

  private void ability(String field, Ability ability, GameContent content, Edits<Ability> edits) {
    add(new Label(Abilities.label(ability.getClass())), LABEL, row);
    List<Abilities.Choice> choices = Abilities.choices(ability, content);
    if (!choices.isEmpty()) {
      String id = field + "-choice";
      Abilities.Choice chosen =
          choices.stream()
              .filter(choice -> choice.id().equals(Abilities.choice(ability)))
              .findFirst()
              .orElse(null);
      add(
          Fields.choice(
              id,
              choices,
              chosen,
              Abilities.Choice::label,
              choice -> edits.apply(id, now -> Abilities.withChoice(now, choice.id()))),
          CHOICE,
          row);
    }
    if (Abilities.hasValues(ability)) {
      for (int level = 1; level <= levels; level++) {
        Edits<List<Integer>> values =
            (id, change) ->
                edits.apply(
                    id, now -> Abilities.withValues(now, change.apply(Abilities.values(now))));
        add(
            number(field, level, Abilities.values(ability), 0, values),
            BEFORE_LEVELS + level,
            row);
      }
    }
  }

  private Node number(
      String field, int level, List<Integer> values, int usual, Edits<List<Integer>> edits) {
    String id = field + "-" + level;
    return Fields.number(
        id,
        LevelValues.at(values, level, usual),
        value ->
            edits.apply(id, now -> LevelValues.with(now, level, value, levels, usual)));
  }

  private static Label muted(String text) {
    Label label = new Label(text);
    label.getStyleClass().addAll(Styles.TEXT_SMALL, Styles.TEXT_MUTED);
    return label;
  }

  private static List<Ability> replaced(List<Ability> all, int index, Ability ability) {
    List<Ability> changed = new ArrayList<>(all);
    changed.set(index, ability);
    return changed;
  }

  private static List<Ability> without(List<Ability> all, int index) {
    List<Ability> fewer = new ArrayList<>(all);
    fewer.remove(index);
    return fewer;
  }
}
