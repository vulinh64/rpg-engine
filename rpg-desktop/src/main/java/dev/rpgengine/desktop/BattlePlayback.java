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
    private int pose;

    /** What just hit the unit, or null. */
    private Impact impact;

    private float impactAge;
    private Direction pushed;

    boolean isFlashing() {
      return impact != null && impact != Impact.BLOCK && impactAge < FLASH_SECONDS;
    }

    /** How far the unit is out of its place because of the hit, in tiles. */
    float recoilX() {
      return impact == null ? 0 : pushed.getDx() * impact.getRecoil() * fading();
    }

    float recoilY() {
      return impact == null ? 0 : pushed.getDy() * impact.getRecoil() * fading();
    }

    int impactFrame() {
      return (int) (impactAge / IMPACT_SECONDS * FigureSheets.IMPACT_FRAMES);
    }

    /** From 1 when the hit lands down to 0. */
    private float fading() {
      return 1 - impactAge / IMPACT_SECONDS;
    }

    private void hit(Impact by, Direction direction) {
      impact = by;
      impactAge = 0;
      pushed = direction;
    }

    private void age(float delta) {
      impactAge += delta;
      if (impactAge >= IMPACT_SECONDS) {
        impact = null;
      }
    }

    private void show(Combatant unit) {
      place(unit.getPosition());
      facing = unit.getFacing();
      health = unit.getHealth();
      visible = unit.isAlive();
    }

    private void place(GridPos pos) {
      x = pos.x();
      y = pos.y();
      pose = FigureSheets.STANDING;
    }
  }

  /** A word or number that rises from a unit and disappears. */
  @RequiredArgsConstructor
  private static final class Popup {
    private final String text;
    private final float x;
    private final float y;
    private final Color color;
    private final boolean large;
    private float age;
  }

  private static final float STEP_SECONDS = 0.09f;
  private static final float POPUP_SECONDS = 0.8f;
  private static final float IMPACT_SECONDS = 0.32f;
  private static final float FLASH_SECONDS = 0.1f;
  private static final float SHAKE_PIXELS = 6;
  private static final float SHAKE_SPEED = 70;

  private final Battle battle;
  private final Consumer<BattleEvent> onEvent;
  private final Map<String, Figure> figures = new HashMap<>();
  private final Deque<BattleEvent> waiting = new ArrayDeque<>();
  private final List<Popup> popups = new ArrayList<>();

  /** The event being shown, or null when the picture is up to date. */
  private BattleEvent current;

  private float elapsed;
  private GridPos walkStart;

  /** The unit whose attack is being shown, or null. */
  private Figure striker;

  /** How the attack being shown lands, or null. */
  private Impact impact;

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
    figures.values().forEach(figure -> figure.age(delta));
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
      float y = popup.y - popup.age * 0.7f;
      if (popup.large) {
        view.largeTag(popup.text, popup.x, y, popup.color);
      } else {
        view.tag(popup.text, popup.x, y, popup.color);
      }
    }
  }

  /** How far the screen is out of place because of a critical hit, in pixels. */
  float shake() {
    for (Figure figure : figures.values()) {
      if (figure.impact == Impact.CRITICAL) {
        return SHAKE_PIXELS
            * figure.fading()
            * (float) Math.cos(figure.impactAge * SHAKE_SPEED);
      }
    }
    return 0;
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
    rest();
    battle.getUnits().forEach(unit -> figure(unit).show(unit));
  }

  private void begin(BattleEvent event) {
    onEvent.accept(event);
    Figure actor = figures.get(event.actor());
    Figure target = figures.get(event.target());
    switch (event.type()) {
      case MOVED -> {
        rest();
        walkStart = GridPos.of((int) actor.x, (int) actor.y);
      }
      case SKILL_USED, ITEM_USED -> strike(event, Impact.MAGIC);
      case HIT -> strike(event, Impact.HIT);
      case CRITICAL_HIT -> strike(event, Impact.CRITICAL);
      case TRAMPLED -> strike(event, Impact.HIT);
      case MISSED -> {
        strike(event, null);
        popup("Miss", target, Color.LIGHT_GRAY);
      }
      case EVADED -> {
        strike(event, null);
        popup("Evade", target, Color.LIGHT_GRAY);
      }
      case BLOCKED -> {
        strike(event, null);
        target.hit(Impact.BLOCK, away(actor, target));
        popup("Block", target, Color.GOLD);
      }
      case DAMAGED -> damage(actor, event);
      case STOLEN -> {
        strike(event, null);
        popup(event.detail(), target, Color.GOLD);
      }
      case STEAL_FAILED -> {
        strike(event, null);
        popup("Failed", target, Color.LIGHT_GRAY);
      }
      case RESTORED -> popup("+" + event.amount() + " RP", target, Color.SKY);
      case HEALED -> {
        target.health += event.amount();
        popup("+" + event.amount(), target, Color.LIME);
      }
      case DRAINED -> popup("+" + event.amount() + " RP", actor, Color.SKY);
      case STATUS_APPLIED -> popup(event.detail(), target, Color.ORANGE);
      case STATUS_RESISTED -> popup("Resist", target, Color.LIGHT_GRAY);
      case DEFEATED -> actor.visible = false;
      // The log says enough.
      case PHASE_STARTED -> rest();
      case STATUS_ENDED -> {
        // Can happen halfway through an attack on several targets, which then goes on.
      }
    }
  }

  private void strike(BattleEvent event, Impact lands) {
    rest();
    impact = lands;
    striker = figures.get(event.actor());
    striker.pose = FigureSheets.ATTACKING;
    // An action ends the unit's turn, so the way it looks now is the way it looked then.
    striker.facing = battle.unit(event.actor()).getFacing();
  }

  private void rest() {
    impact = null;
    if (striker != null) {
      striker.pose = FigureSheets.STANDING;
      striker = null;
    }
  }

  private void damage(Figure figure, BattleEvent event) {
    figure.health -= event.amount();
    // Damage with a detail comes from a status, not from the attack.
    boolean struck = striker != null && impact != null && event.detail() == null;
    if (struck) {
      figure.hit(impact, away(striker, figure));
    }
    if (struck && impact == Impact.CRITICAL) {
      popups.add(new Popup("Critical! -" + event.amount(), figure.x, figure.y, Color.GOLD, true));
    } else {
      popup("-" + event.amount(), figure, Color.SCARLET);
    }
  }

  private void popup(String text, Figure figure, Color color) {
    popups.add(new Popup(text, figure.x, figure.y, color, false));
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
    figure.pose = step % FigureSheets.WALK_FRAMES;
    figure.x = from.x() + (to.x() - from.x()) * part;
    figure.y = from.y() + (to.y() - from.y()) * part;
  }

  /** The direction in which one unit pushes another. */
  private static Direction away(Figure from, Figure to) {
    return Direction.towards(
        GridPos.of((int) from.x, (int) from.y), GridPos.of((int) to.x, (int) to.y));
  }

  private static float seconds(BattleEvent event) {
    return switch (event.type()) {
      case MOVED -> event.path().size() * STEP_SECONDS;
      case HIT, CRITICAL_HIT, STATUS_ENDED -> 0;
      case DEFEATED, PHASE_STARTED, TRAMPLED -> 0.25f;
      case SKILL_USED, ITEM_USED, DRAINED, STATUS_APPLIED, STATUS_RESISTED -> 0.35f;
      case MISSED, EVADED, BLOCKED, DAMAGED, HEALED, RESTORED -> 0.45f;
      case STOLEN, STEAL_FAILED -> 0.6f;
    };
  }
}
