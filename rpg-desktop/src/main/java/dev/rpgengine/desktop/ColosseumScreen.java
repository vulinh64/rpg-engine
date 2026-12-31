package dev.rpgengine.desktop;

import com.badlogic.gdx.Screen;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.world.Colosseum;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Picks the opponents of a fight for a ticket: how many of each, and their level. */
final class ColosseumScreen extends ScreenAdapter {

  private static final int LEFT = 40;
  private static final int RIGHT_EDGE = 600;
  private static final int FIRST_ROW = 72;
  private static final int ROW = 22;
  private static final int VISIBLE = 12;

  private final RpgGame game;
  private final Screen back;
  private final Canvas canvas;
  private final Colosseum colosseum;
  private final List<UnitDefinition> opponents;
  private final ItemText text;

  /** Unit id to how many of them. Kept by the game, so the same fight is quick to repeat. */
  private final Map<String, Integer> counts;

  private int level;
  private int row;

  ColosseumScreen(
      RpgGame game, Command.Colosseum rules, Map<String, Integer> counts, Screen back) {
    this.game = game;
    this.back = back;
    this.canvas = game.getCanvas();
    this.colosseum = game.getWorld().colosseum(rules);
    this.opponents = colosseum.opponents();
    this.text = new ItemText(game.getWorld().getContent());
    this.counts = counts;
    this.level = colosseum.highestLevel();
  }

  @Override
  public void render(float delta) {
    if (Keys.cancel()) {
      game.setScreen(back);
      return;
    }
    row = Keys.select(row, fightRow() + 1);
    change(Keys.sideways());
    if (Keys.confirm() && row == fightRow() && colosseum.canEnter(units(), level)) {
      game.fight(colosseum.enter(units(), level));
      return;
    }
    draw();
  }

  private void change(int step) {
    if (step == 0) {
      return;
    }
    if (row == levelRow()) {
      level = Math.clamp((long) level + step, 1, colosseum.highestLevel());
    } else if (row < levelRow() && (step < 0 || units().size() < colosseum.mostUnits())) {
      counts.merge(opponents.get(row).id(), step, (now, more) -> Math.max(0, now + more));
    }
  }

  private int levelRow() {
    return opponents.size();
  }

  private int fightRow() {
    return opponents.size() + 1;
  }

  private List<String> units() {
    return opponents.stream()
        .map(UnitDefinition::id)
        .flatMap(id -> Collections.nCopies(count(id), id).stream())
        .toList();
  }

  private int count(String id) {
    return Math.max(0, counts.getOrDefault(id, 0));
  }

  private void draw() {
    canvas.begin();
    canvas.panel(20, 20, Canvas.WIDTH - 40f, Canvas.HEIGHT - 40f);
    canvas.text("Colosseum", LEFT, 36, Color.GOLD);
    canvas.right(text.money(game.getWorld().getState().getMoney()), RIGHT_EDGE, 36, Color.WHITE);
    int first = Math.max(0, row - VISIBLE + 1);
    for (int i = first; i < Math.min(fightRow() + 1, first + VISIBLE); i++) {
      drawRow(i, FIRST_ROW + (i - first) * (float) ROW);
    }
    drawTerms();
    canvas.text(
        "Left and right change, Enter on the last line fights, Escape leaves",
        LEFT,
        Canvas.HEIGHT - 46f,
        Color.GRAY);
    canvas.end();
  }

  private void drawRow(int index, float y) {
    Color color = index == row ? Color.GOLD : Color.WHITE;
    if (index == fightRow()) {
      boolean possible = colosseum.canEnter(units(), level);
      canvas.text(
          "Buy a ticket and fight", LEFT, y, possible || index == row ? color : Color.GRAY);
      return;
    }
    boolean isLevel = index == levelRow();
    String label = isLevel ? "Level" : opponents.get(index).name();
    String value = String.valueOf(isLevel ? level : count(opponents.get(index).id()));
    canvas.text(label, LEFT, y, color);
    canvas.text(index == row ? "< " + value + " >" : value, 220, y, color);
    if (!isLevel) {
      int each = colosseum.money(List.of(opponents.get(index).id()), level);
      canvas.right(text.money(each) + " each", RIGHT_EDGE, y, Color.LIGHT_GRAY);
    }
  }

  private void drawTerms() {
    List<String> units = units();
    canvas.text(
        "Opponents: %d of %d".formatted(units.size(), colosseum.mostUnits()),
        LEFT,
        346,
        Color.LIGHT_GRAY);
    canvas.text(
        "A victory brings %s and %,d experience"
            .formatted(
                text.money(colosseum.money(units, level)), colosseum.experience(units, level)),
        LEFT,
        366,
        Color.GOLD);
    canvas.text(
        "The ticket costs %s. It includes a rest.".formatted(text.money(colosseum.ticket())),
        LEFT,
        386,
        Color.LIGHT_GRAY);
    if (game.getWorld().getState().getMoney() < colosseum.ticket()) {
      canvas.text("You can't afford it", LEFT, 406, Color.SALMON);
    }
  }
}
