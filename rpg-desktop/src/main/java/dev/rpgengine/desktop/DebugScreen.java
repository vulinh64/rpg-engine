package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.world.DebugStart;
import dev.rpgengine.core.world.GameState;
import dev.rpgengine.core.world.Gear;
import dev.rpgengine.core.world.Place;
import dev.rpgengine.core.world.Training;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Sets up a game for trying things out. It remembers the choices for the next time. */
final class DebugScreen extends ScreenAdapter {

  private static final int LEVEL = 0;
  private static final int MONEY = 1;
  private static final int SKILLS = 2;
  private static final int EQUIPMENT = 3;
  private static final int PLACE = 4;
  private static final int USABLE = 5;
  private static final int SETTINGS = 6;

  private static final int LEFT = 40;
  private static final int VALUE = 260;
  private static final int ROW = 20;
  private static final int FIRST_ITEM = 212;
  private static final int VISIBLE = 9;

  private static final List<Integer> AMOUNTS =
      List.of(
          0, 100, 1000, 5000, 10_000, 50_000, 100_000, 200_000, 500_000, GameState.MOST_MONEY);
  private static final List<Integer> COUNTS = List.of(0, 1, 2, 3, 5, 10, 20, 50, 99);

  private final RpgGame game;
  private final Canvas canvas;
  private final GameContent content;
  private final ItemText text;
  private final List<ItemDefinition> items;
  private final List<Place> places;

  /** Item id to how many of them are in the bag. */
  private final Map<String, Integer> counts;

  private int chosen;
  private int level;
  private int money;
  private int place;
  private Training training = Training.BEGINNER;
  private Gear gear = Gear.STARTING;

  /** Everything is as in a new game at first. */
  DebugScreen(RpgGame game, GameContent content) {
    this.game = game;
    this.canvas = game.getCanvas();
    this.content = content;
    this.text = new ItemText(content);
    this.items = content.items();
    this.places = DebugStart.places(content);
    this.counts = new HashMap<>(content.start().items());
    this.level = content.start().level();
    this.money = content.start().money();
  }

  @Override
  public void render(float delta) {
    if (Keys.cancel()) {
      game.returnToTitle();
      return;
    }
    if (Keys.confirm()) {
      game.debug(start().begin(content, Dice.random()));
      return;
    }
    chosen = Keys.select(chosen, SETTINGS + items.size());
    change(Keys.sideways());
    draw();
  }

  private DebugStart start() {
    return DebugStart.builder()
        .place(places.get(place))
        .level(level)
        .money(money)
        .training(training)
        .gear(gear)
        .items(counts)
        .build();
  }

  private void change(int step) {
    if (step == 0) {
      return;
    }
    switch (chosen) {
      case LEVEL -> level = Math.floorMod(level - 1 + step, content.levelCap()) + 1;
      case MONEY -> money = next(AMOUNTS, money, step);
      case SKILLS -> {
        Training[] all = Training.values();
        training = all[Math.floorMod(training.ordinal() + step, all.length)];
      }
      case EQUIPMENT -> {
        Gear[] all = Gear.values();
        gear = all[Math.floorMod(gear.ordinal() + step, all.length)];
      }
      case PLACE -> place = Math.floorMod(place + step, places.size());
      case USABLE -> {
        int count = next(COUNTS, Math.max(0, usableCount()), step);
        usable().forEach(item -> counts.put(item.id(), count));
      }
      default -> {
        String id = items.get(chosen - SETTINGS).id();
        counts.put(id, next(COUNTS, count(id), step));
      }
    }
  }

  private List<ItemDefinition> usable() {
    return items.stream()
        .filter(item -> item.kind() == ItemKind.CONSUMABLE || item.kind() == ItemKind.BATTLE)
        .toList();
  }

  /** How many there are of each usable item, or -1 if that differs. */
  private int usableCount() {
    List<Integer> different =
        usable().stream().map(item -> count(item.id())).distinct().toList();
    return different.size() == 1 ? different.getFirst() : -1;
  }

  private int count(String id) {
    return counts.getOrDefault(id, 0);
  }

  private void draw() {
    canvas.begin();
    canvas.panel(20, 20, Canvas.WIDTH - 40f, Canvas.HEIGHT - 40f);
    canvas.text("Debug mode", LEFT, 34, Color.GOLD);
    int each = usableCount();
    setting(LEVEL, "Level", String.valueOf(level));
    setting(MONEY, "Money", text.money(money));
    setting(SKILLS, "Skills", ArenaScreen.describe(training));
    setting(EQUIPMENT, "Weapons and armor worn", ArenaScreen.describe(gear));
    setting(PLACE, "Start in", content.map(places.get(place).map()).name());
    setting(USABLE, "Every potion and battle item", each < 0 ? "different" : "x" + each);
    canvas.text("In the bag", LEFT, FIRST_ITEM - 24f, Color.SKY);
    int first = Math.max(0, chosen - SETTINGS - VISIBLE + 1);
    for (int i = first; i < Math.min(items.size(), first + VISIBLE); i++) {
      ItemDefinition item = items.get(i);
      line(
          SETTINGS + i,
          item.name(),
          "x" + count(item.id()),
          FIRST_ITEM + (i - first) * (float) ROW,
          count(item.id()) == 0 ? Color.GRAY : Color.WHITE);
    }
    if (chosen >= SETTINGS) {
      ItemDefinition item = items.get(chosen - SETTINGS);
      canvas.text(text.describe(item), LEFT, 398, Color.GOLD);
      canvas.text(text.wearers(item), LEFT, 416, Color.LIGHT_GRAY);
    }
    canvas.text("Arrows change, Enter starts, Escape goes back", LEFT, 438, Color.GRAY);
    canvas.end();
  }

  private void setting(int index, String label, String value) {
    line(index, label, value, 60 + index * (float) ROW, Color.WHITE);
  }

  private void line(int index, String label, String value, float y, Color usual) {
    Color color = index == chosen ? Color.GOLD : usual;
    canvas.text(label, LEFT, y, color);
    canvas.text(index == chosen ? "< " + value + " >" : value, VALUE, y, color);
  }

  /** The next bigger or smaller step, starting over at the ends. */
  static int next(List<Integer> steps, int now, int direction) {
    if (direction > 0) {
      return steps.stream().filter(step -> step > now).findFirst().orElse(steps.getFirst());
    }
    return steps.reversed().stream()
        .filter(step -> step < now)
        .findFirst()
        .orElse(steps.getLast());
  }
}
