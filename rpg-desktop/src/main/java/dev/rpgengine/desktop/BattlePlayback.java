package dev.rpgengine.desktop;

import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleEvent;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Shows battle events one after another. The rules apply an action at once, so this keeps its own
 * picture of every unit, which catches up event by event.
 */
final class BattlePlayback {

  /** A unit as the player sees it at this moment. */
  @Getter
  static final class Figure {

    private float x;
    private float y;
    private Direction facing;
    private int health;
    private boolean visible;

    private void show(Combatant unit) {
      place(unit.getPosition());
      facing = unit.getFacing();
      health = unit.getHealth();
      visible = unit.isAlive();
    }

    private void place(GridPos pos) {
      x = pos.x();
      y = pos.y();
    }
  }

  /** A word or number that rises from a unit and disappears. */
  @RequiredArgsConstructor
  private static final class Popup {
    private final String text;
    private final float x;
    private final float y;
    private final Color color;
    private float age;
  }

  private static final float STEP_SECONDS = 0.09f;
  private static final float POPUP_SECONDS = 0.8f;

  private final Battle battle;
  private final Consumer<BattleEvent> onEvent;
  private final Map<String, Figure> figures = new HashMap<>();
  private final Deque<BattleEvent> waiting = new ArrayDeque<>();
  private final List<Popup> popups = new ArrayList<>();

  /** The event being shown, or null when the picture is up to date. */
  private BattleEvent current;

  private float elapsed;
  private GridPos walkStart;

  /**
   * @param onEvent told about each event when it starts to show
   */
  BattlePlayback(Battle battle, Consumer<BattleEvent> onEvent) {
    this.battle = battle;
    this.onEvent = onEvent;
    battle.getUnits().forEach(unit -> figures.put(unit.getId(), new Figure()));
    catchUp();
  }

  void play(List<BattleEvent> events) {
    waiting.addAll(events);
    if (!busy()) {
      startNext();
    }
  }

  boolean busy() {
    return current != null;
  }

  /** Whether the unit is the one acting right now. */
  boolean isActing(Combatant unit) {
    return busy() && unit.getId().equals(current.actor());
  }

  Figure figure(Combatant unit) {
    return figures.get(unit.getId());
  }

  void update(float delta) {
    popups.forEach(popup -> popup.age += delta);
    popups.removeIf(popup -> popup.age >= POPUP_SECONDS);
    if (!busy()) {
      return;
    }
    elapsed += delta;
    if (current.type() == BattleEvent.Type.MOVED) {
      walk();
    }
    if (elapsed >= seconds(current)) {
      startNext();
    }
  }

  void drawPopups(MapView view) {
    for (Popup popup : popups) {
      view.tag(popup.text, popup.x, popup.y - popup.age * 0.7f, popup.color);
    }
  }

  /** Shows the next event that takes time, and everything before it at once. */
  private void startNext() {
    current = null;
    while (current == null && !waiting.isEmpty()) {
      BattleEvent event = waiting.remove();
      begin(event);
      if (seconds(event) > 0) {
        current = event;
        elapsed = 0;
      }
    }
    if (current == null) {
      catchUp();
    }
  }

  private void catchUp() {
    battle.getUnits().forEach(unit -> figure(unit).show(unit));
  }

  private void begin(BattleEvent event) {
    onEvent.accept(event);
    Figure actor = figures.get(event.actor());
    Figure target = figures.get(event.target());
    switch (event.type()) {
      case MOVED -> walkStart = GridPos.of((int) actor.x, (int) actor.y);
      // An action ends the unit's turn, so the way it looks now is the way it looked then.
      case SKILL_USED, HIT -> actor.facing = battle.unit(event.actor()).getFacing();
      case MISSED -> {
        actor.facing = battle.unit(event.actor()).getFacing();
        popup("Miss", target, Color.LIGHT_GRAY);
      }
      case EVADED -> {
        actor.facing = battle.unit(event.actor()).getFacing();
        popup("Evade", target, Color.LIGHT_GRAY);
      }
      case CRITICAL_HIT -> {
        actor.facing = battle.unit(event.actor()).getFacing();
        popup("Critical!", target, Color.GOLD);
      }
      case DAMAGED -> {
        actor.health -= event.amount();
        popup("-" + event.amount(), actor, Color.SCARLET);
      }
      case HEALED -> {
        target.health += event.amount();
        popup("+" + event.amount(), target, Color.LIME);
      }
      case DRAINED -> popup("+" + event.amount() + " RP", actor, Color.SKY);
      case STATUS_APPLIED -> popup(event.detail(), target, Color.ORANGE);
      case STATUS_RESISTED -> popup("Resist", target, Color.LIGHT_GRAY);
      case DEFEATED -> actor.visible = false;
      case PHASE_STARTED, STATUS_ENDED -> {
        // The log says enough.
      }
    }
  }

  private void popup(String text, Figure figure, Color color) {
    popups.add(new Popup(text, figure.x, figure.y, color));
  }

  private void walk() {
    List<GridPos> path = current.path();
    Figure figure = figures.get(current.actor());
    float walked = elapsed / STEP_SECONDS;
    int step = (int) walked;
    if (step >= path.size()) {
      figure.place(path.getLast());
      return;
    }
    GridPos from = step == 0 ? walkStart : path.get(step - 1);
    GridPos to = path.get(step);
    float part = walked - step;
    figure.facing = Direction.towards(from, to);
    figure.x = from.x() + (to.x() - from.x()) * part;
    figure.y = from.y() + (to.y() - from.y()) * part;
  }

  private static float seconds(BattleEvent event) {
    return switch (event.type()) {
      case MOVED -> event.path().size() * STEP_SECONDS;
      case HIT, STATUS_ENDED -> 0;
      case CRITICAL_HIT, DEFEATED, PHASE_STARTED -> 0.25f;
      case SKILL_USED, DRAINED, STATUS_APPLIED, STATUS_RESISTED -> 0.35f;
      case MISSED, EVADED, DAMAGED, HEALED -> 0.45f;
    };
  }
}
