package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.world.Arena;
import dev.rpgengine.core.world.Encounter;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Gear;
import dev.rpgengine.core.world.Training;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;

/** Picks a battle to try out. It remembers the choices, so the same battle can be fought again. */
final class ArenaScreen extends ScreenAdapter {

  @RequiredArgsConstructor
  private enum Setting {
    ENEMIES("Enemies"),
    PARTY_LEVEL("Party level"),
    ENEMY_LEVEL("Enemy level"),
    MAP("Map"),
    SKILLS("Skills"),
    WEAPONS("Weapons");

    private final String label;
  }

  private final RpgGame game;
  private final Canvas canvas;
  private final GameContent content;
  private final List<Encounter> encounters;
  private final List<GameMap> maps;
  private Setting chosen = Setting.ENEMIES;
  private int encounter;
  private int partyLevel;
  private int enemyLevel;
  private int battlefield;
  private Training training = Training.BEGINNER;
  private Gear gear = Gear.BOTH_HANDS;

  ArenaScreen(RpgGame game, GameContent content) {
    this.game = game;
    this.canvas = game.getCanvas();
    this.content = content;
    this.encounters = Encounter.all(content);
    this.maps = Arena.maps(content);
    useDefaults();
  }

  @Override
  public void render(float delta) {
    if (Keys.cancel()) {
      game.explore();
      return;
    }
    if (Keys.confirm()) {
      game.fight(Arena.prepare(content, setup(), Dice.random()));
      return;
    }
    chosen = Keys.select(chosen);
    change(Keys.sideways());
    draw();
  }

  private void change(int step) {
    if (step == 0) {
      return;
    }
    switch (chosen) {
      case ENEMIES -> {
        encounter = Math.floorMod(encounter + step, encounters.size());
        useDefaults();
      }
      case PARTY_LEVEL -> partyLevel = Math.clamp((long) partyLevel + step, 1, content.levelCap());
      case ENEMY_LEVEL -> enemyLevel = Math.clamp((long) enemyLevel + step, 1, content.levelCap());
      case SKILLS -> {
        Training[] all = Training.values();
        training = all[Math.floorMod(training.ordinal() + step, all.length)];
      }
      case WEAPONS -> {
        Gear[] all = Gear.values();
        gear = all[Math.floorMod(gear.ordinal() + step, all.length)];
      }
      case MAP -> battlefield = Math.floorMod(battlefield + step, maps.size());
    }
  }

  /** An encounter is meant for a party of its own level, on its own map. */
  private void useDefaults() {
    Encounter usual = encounters.get(encounter);
    partyLevel = usual.level();
    enemyLevel = usual.level();
    battlefield = maps.stream().map(GameMap::id).toList().indexOf(usual.map());
  }

  private Arena.Setup setup() {
    return Arena.Setup.builder()
        .map(maps.get(battlefield).id())
        .partyLevel(partyLevel)
        .enemyLevel(enemyLevel)
        .units(encounters.get(encounter).units())
        .training(training)
        .gear(gear)
        .build();
  }

  private void draw() {
    canvas.begin();
    canvas.panel(60, 90, 520, 260);
    canvas.centered("Test arena", 320, 108, Color.GOLD);
    for (Setting setting : Setting.values()) {
      line(setting, value(setting));
    }
    canvas.centered("Arrows change, Enter fights, Escape goes back", 320, 326, Color.LIGHT_GRAY);
    canvas.end();
  }

  private String value(Setting setting) {
    return switch (setting) {
      case ENEMIES -> describe(encounters.get(encounter).units());
      case PARTY_LEVEL -> String.valueOf(partyLevel);
      case ENEMY_LEVEL -> String.valueOf(enemyLevel);
      case MAP -> maps.get(battlefield).name();
      case SKILLS -> describe(training);
      case WEAPONS -> describe(gear);
    };
  }

  private void line(Setting setting, String value) {
    float y = 150 + setting.ordinal() * 29f;
    Color color = setting == chosen ? Color.GOLD : Color.WHITE;
    canvas.text(setting.label, 90, y, color);
    canvas.text(setting == chosen ? "< " + value + " >" : value, 210, y, color);
  }

  private String describe(List<String> units) {
    Map<String, Long> counts =
        units.stream()
            .collect(
                Collectors.groupingBy(
                    id -> content.unit(id).name(), LinkedHashMap::new, Collectors.counting()));
    return counts.entrySet().stream()
        .map(entry -> entry.getValue() + " " + entry.getKey())
        .collect(Collectors.joining(", "));
  }

  static String describe(Training training) {
    return switch (training) {
      case BEGINNER -> "as at the start";
      case POINTS_SPENT -> "skill points spent";
      case MASTER -> "everything, at its highest level";
    };
  }

  static String describe(Gear gear) {
    return switch (gear) {
      case STARTING -> "as at the start";
      case BOTH_HANDS -> "of their level, with shield and second dagger";
      case ONE_WEAPON -> "of their level, other hand empty";
      case EVERYTHING -> "everything of their level, armor too";
    };
  }
}
