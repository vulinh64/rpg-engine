package dev.rpgengine.editor;

import atlantafx.base.theme.Styles;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.UnitDefinition;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javafx.geometry.HPos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;

/** What a unit's stats come to, without equipment, at a few levels and at one to choose. */
final class StatPreview extends GridPane {

  private static final List<String> NAMES =
      List.of("HP", "RP", "Attack", "Defence", "Spell power", "Move", "", "Strength",
          "Intelligence", "Vitality", "Speed");
  private static final int STEP = 5;

  private final int levelCap;
  private final ComboBox<Integer> chosen;
  private UnitDefinition unit;

  StatPreview(UnitDefinition unit, int levelCap, int level) {
    this.unit = unit;
    this.levelCap = levelCap;
    this.chosen =
        Fields.choice(
            "preview-level",
            IntStream.rangeClosed(1, levelCap).boxed().toList(),
            Math.min(level, levelCap),
            each -> "Level " + each,
            _ -> fill());
    getStyleClass().add("stat-preview");
    add(chosen, 1, 0);
    fill();
  }

  void show(UnitDefinition changed) {
    unit = changed;
    fill();
  }

  int level() {
    return chosen.getValue();
  }

  /** Leaves the chooser alone, because it may be what this is called from. */
  private void fill() {
    getChildren().removeIf(node -> node != chosen);
    column(1, level(), true);
    List<Integer> levels =
        Stream.concat(
                Stream.of(1),
                IntStream.rangeClosed(1, levelCap / STEP).mapToObj(step -> step * STEP))
            .toList();
    for (int i = 0; i < levels.size(); i++) {
      Label title = Fields.muted("Level " + levels.get(i));
      setHalignment(title, HPos.RIGHT);
      add(title, i + 2, 0);
      column(i + 2, levels.get(i), false);
    }
    for (int row = 0; row < NAMES.size(); row++) {
      add(new Label(NAMES.get(row)), 0, row + 1);
    }
  }

  private void column(int column, int level, boolean strong) {
    List<String> values = values(level);
    for (int row = 0; row < values.size(); row++) {
      Label value = new Label(values.get(row));
      value.setId("preview-" + column + "-" + row);
      if (strong) {
        value.getStyleClass().add(Styles.TEXT_BOLD);
      }
      setHalignment(value, HPos.RIGHT);
      add(value, column, row + 1);
    }
  }

  private List<String> values(int level) {
    Stats stats = unit.growth().at(level, levelCap);
    return Stream.of(
            stats.maxHealth(),
            stats.maxResource(),
            stats.attack() + unit.weaponPower(),
            stats.defence() + unit.armor(),
            stats.intelligence(),
            stats.move(),
            "",
            stats.strength(),
            stats.intelligence(),
            stats.vitality(),
            stats.speed())
        .map(String::valueOf)
        .toList();
  }
}
