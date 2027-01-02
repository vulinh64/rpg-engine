package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleAi;
import dev.rpgengine.core.battle.BattleEvent;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Outcome;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.Skill;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.PartyBag;
import dev.rpgengine.core.world.Rewards;
import dev.rpgengine.core.world.World;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.Getter;

/** The player's side of a battle, on the map where it broke out. */
final class BattleScreen extends ScreenAdapter {

  private enum Mode {
    BROWSE,
    /** The menu of a tile with nobody on it. */
    GROUND,
    MOVE,
    MENU,
    SPELLS,
    ITEMS,
    AIM,
    OVER
  }

  /** A line of the menu, and what choosing it does. */
  @Builder
  private record Entry(String label, Runnable choose) {}

  /** How much faster events play while confirm is held. */
  private static final int FAST = 4;

  private static final int LOG_LINES = 5;
  private static final int PANEL_HEIGHT = 150;
  private static final int INFO_HEIGHT = 56;
  private static final Color MOVE_TILE = new Color(0x1e8cffb0);
  private static final Color RANGE_TILE = new Color(0xd4704f80);
  private static final Color AREA_TILE = new Color(0xf0d060a0);
  private static final Color HERO = new Color(0x3fd46aff);
  private static final Color DONE = new Color(0x80808cff);

  /** How far an attacker leans towards its target, in tiles. */
  private static final float LUNGE = 0.25f;

  private final RpgGame game;
  private final World world;
  private final boolean arena;
  private final Canvas canvas;
  @Getter private final GameMap map;
  private final MapView view;
  private final EnemyGroup enemies;
  @Getter private final Battle battle;
  private final BattlePlayback playback;
  private final BattleAi ai;
  private final Deque<String> log = new ArrayDeque<>();

  private Mode mode = Mode.BROWSE;
  @Getter private GridPos cursor;
  private Combatant selected;
  private int menuIndex;

  /** Where the hero's menu was left for its spells or items. */
  private int actionIndex;

  /** The menu in which the aimed action was chosen. */
  private Mode aimedFrom = Mode.MENU;

  /** The hero picked last, from which the search for the next one starts. */
  private Combatant lastPicked;

  /** What is being aimed, or was last. */
  private BattleAction aimed;

  private Rewards rewards;

  /**
   * @param arena whether this is a test battle, which changes nothing in the game being played
   */
  BattleScreen(RpgGame game, World world, EnemyGroup enemies, boolean arena) {
    this.game = game;
    this.world = world;
    this.arena = arena;
    this.canvas = game.getCanvas();
    this.map = world.map();
    this.view = new MapView(game, map, INFO_HEIGHT, PANEL_HEIGHT);
    this.enemies = enemies;
    this.battle = world.startBattle(enemies);
    this.playback = new BattlePlayback(battle, this::report);
    this.ai = new BattleAi(map, Dice.random());
    this.cursor = battle.living(Team.HEROES).getFirst().getPosition();
    log.add("Battle! Pick a hero with Enter. Tab ends your turn.");
  }

  @Override
  public void render(float delta) {
    update(delta);
    if (game.getScreen() == this) {
      draw();
    }
  }

  /** Whether nothing happens until the player presses a key. */
  boolean idle() {
    return !playback.busy()
        && (mode == Mode.OVER
            || (battle.outcome() == Outcome.ONGOING
                && battle.getActiveTeam() == Team.HEROES
                && !battle.phaseComplete()));
  }

  /** What the player has to do now, in a few words. */
  String task() {
    return switch (mode) {
      case BROWSE -> "pick a hero who can act";
      case MOVE -> "pick a tile to walk to for " + selected.name();
      case AIM -> "pick a target for " + selected.name();
      case GROUND, MENU, SPELLS, ITEMS -> "choose from the menu";
      case OVER -> "the battle is over";
    };
  }

  /** Whether the cursor can be moved. */
  boolean pointing() {
    return !inMenu() && mode != Mode.OVER;
  }

  /** Whether the hero can walk to the tile or reach it with what is being aimed. */
  boolean offers(GridPos pos) {
    return switch (mode) {
      case MOVE -> battle.reachable(selected).contains(pos);
      case AIM -> inRange(pos);
      case BROWSE, GROUND, MENU, SPELLS, ITEMS, OVER -> false;
    };
  }

  private void update(float delta) {
    playback.update(Keys.confirmHeld() ? delta * FAST : delta);
    if (playback.busy()) {
      return;
    }
    if (mode == Mode.OVER) {
      updateOver();
    } else if (battle.outcome() != Outcome.ONGOING) {
      finish();
    } else if (battle.getActiveTeam() == Team.ENEMIES) {
      updateEnemies();
    } else if (battle.phaseComplete()) {
      endPhase();
    } else {
      updatePlayer();
    }
  }

  private void updateOver() {
    if (!Keys.confirm()) {
      return;
    }
    if (arena) {
      game.openArena();
    } else if (battle.outcome() == Outcome.WON) {
      game.explore();
    } else if (enemies.exhibition()) {
      world.loseExhibition(battle, enemies);
      game.explore();
    } else {
      game.retry();
    }
  }

  private void finish() {
    mode = Mode.OVER;
    if (battle.outcome() == Outcome.WON) {
      rewards = world.finishBattle(battle, enemies);
    }
  }

  private void updateEnemies() {
    Optional<Combatant> next =
        battle.living(Team.ENEMIES).stream().filter(Combatant::canAct).findFirst();
    if (next.isPresent()) {
      playback.play(ai.takeTurn(battle, next.get()));
      cursor = next.get().getPosition();
    } else {
      endPhase();
    }
  }

  private void endPhase() {
    playback.play(battle.endPhase());
    mode = Mode.BROWSE;
    selected = null;
    if (battle.getActiveTeam() == Team.HEROES && battle.outcome() == Outcome.ONGOING) {
      cursor = battle.living(Team.HEROES).getFirst().getPosition();
    }
  }

  private void updatePlayer() {
    if (Keys.endPhase()) {
      endPhase();
      return;
    }
    if (inMenu()) {
      updateMenu();
      return;
    }
    Keys.directionPressed().map(cursor::step).filter(map::contains).ifPresent(pos -> cursor = pos);
    if (Keys.cancel()) {
      cancel();
    } else if (Keys.confirm()) {
      confirm();
    }
  }

  private void cancel() {
    switch (mode) {
      case GROUND -> mode = Mode.BROWSE;
      case AIM -> {
        cursor = selected.getPosition();
        mode = aimedFrom;
      }
      case SPELLS, ITEMS -> {
        mode = Mode.MENU;
        menuIndex = actionIndex;
      }
      case MENU -> {
        // Back to choosing a spot, as long as the hero has not acted.
        cursor = selected.getPosition();
        if (selected.canMove()) {
          mode = Mode.MOVE;
        } else {
          deselect();
        }
      }
      case MOVE -> takeBackMove();
      case BROWSE -> {
        if (arena) {
          game.openArena();
        }
      }
      case OVER -> {
        // Handled elsewhere.
      }
    }
  }

  /** Returns the hero to where its turn began; a hero already there is let go. */
  private void takeBackMove() {
    GridPos start = selected.getTurnStart();
    if (selected.getPosition().equals(start) || !battle.reachable(selected).contains(start)) {
      cursor = selected.getPosition();
      deselect();
    } else {
      playback.play(battle.move(selected, start));
      cursor = start;
    }
  }

  private void deselect() {
    mode = Mode.BROWSE;
    selected = null;
  }

  private void confirm() {
    switch (mode) {
      case BROWSE -> {
        Optional<Combatant> unit = battle.unitAt(cursor);
        if (unit.isEmpty()) {
          mode = Mode.GROUND;
          menuIndex = 0;
        } else if (unit.get().getTeam() == Team.HEROES && unit.get().canAct()) {
          pick(unit.get());
        }
      }
      case MOVE -> {
        if (battle.reachable(selected).contains(cursor)) {
          playback.play(battle.move(selected, cursor));
          openMenu();
        }
      }
      case AIM -> act();
      case GROUND, MENU, SPELLS, ITEMS, OVER -> {
        // Handled elsewhere.
      }
    }
  }

  private void pick(Combatant hero) {
    selected = hero;
    lastPicked = hero;
    cursor = hero.getPosition();
    if (hero.canMove()) {
      mode = Mode.MOVE;
    } else {
      openMenu();
    }
  }

  private void openMenu() {
    mode = Mode.MENU;
    menuIndex = 0;
    cursor = selected.getPosition();
  }

  private void updateMenu() {
    List<Entry> entries = menuEntries();
    menuIndex = Keys.select(menuIndex, entries.size());
    if (Keys.cancel()) {
      cancel();
    } else if (Keys.confirm()) {
      entries.get(menuIndex).choose().run();
    } else if (mode == Mode.MENU && Keys.sideways() != 0) {
      turn(Keys.sideways() > 0);
    }
  }

  private void turn(boolean clockwise) {
    Direction facing = selected.getFacing().clockwise();
    battle.face(selected, clockwise ? facing : facing.clockwise().clockwise());
  }

  private void aim(BattleAction action) {
    aimed = action;
    aimedFrom = mode;
    mode = Mode.AIM;
    // Start where it hits the most, so most attacks need no aiming at all. If that is the same in
    // several places, rather on somebody who is hit than beside them.
    cursor =
        bestAim(
            Stream.concat(
                    battle.getUnits().stream()
                        .filter(Combatant::isAlive)
                        .filter(unit -> action.targets(unit.getPosition()).contains(unit))
                        .map(Combatant::getPosition),
                    tiles())
                .filter(this::inRange)
                .toList(),
            pos -> action.targets(pos).size(),
            selected.getPosition());
  }

  private Stream<GridPos> tiles() {
    return IntStream.range(0, map.width() * map.height())
        .mapToObj(i -> GridPos.of(i % map.width(), i / map.width()));
  }

  private void act() {
    if (inRange(cursor) && !aimed.targets(cursor).isEmpty()) {
      playback.play(aimed.perform(cursor));
      deselect();
    }
  }

  private boolean inRange(GridPos pos) {
    return selected.getPosition().distanceTo(pos) <= aimed.range();
  }

  private List<Entry> menuEntries() {
    return switch (mode) {
      case GROUND -> groundEntries();
      case SPELLS -> spellEntries();
      case ITEMS -> itemEntries();
      default -> actionEntries();
    };
  }

  private List<Entry> groundEntries() {
    Combatant next = nextHero();
    return List.of(entry("Next hero: " + next.name(), () -> pick(next)), flee());
  }

  private Entry flee() {
    return possible("Flee", arena || world.canEscape(enemies), this::escape);
  }

  /** The next hero who can still act, in party order after the one picked last. */
  private Combatant nextHero() {
    List<Combatant> heroes =
        battle.getUnits().stream().filter(unit -> unit.getTeam() == Team.HEROES).toList();
    int last = heroes.indexOf(lastPicked);
    return IntStream.rangeClosed(1, heroes.size())
        .mapToObj(step -> heroes.get((last + step) % heroes.size()))
        .filter(Combatant::canAct)
        .findFirst()
        .orElseThrow();
  }

  private void escape() {
    if (arena) {
      game.openArena();
    } else {
      world.escape(battle, enemies);
      game.escaped();
    }
  }

  private boolean inMenu() {
    return switch (mode) {
      case GROUND, MENU, SPELLS, ITEMS -> true;
      case BROWSE, MOVE, AIM, OVER -> false;
    };
  }

  private List<Entry> actionEntries() {
    BattleActions actions = new BattleActions(battle, selected);
    List<Entry> entries = new ArrayList<>();
    entries.add(entry("Attack", () -> aim(actions.attack())));
    entries.add(
        possible("Spell", !battle.skillsOf(selected).isEmpty(), () -> openList(Mode.SPELLS)));
    if (selected.getDefinition().canSteal()) {
      entries.add(entry("Steal", () -> aim(actions.steal())));
    }
    if (!battleItems().isEmpty()) {
      entries.add(entry("Item", () -> openList(Mode.ITEMS)));
    }
    Combatant next = nextHero();
    entries.add(possible("Next hero", next != selected, () -> pick(next)));
    entries.add(flee());
    return entries;
  }

  private List<Entry> spellEntries() {
    BattleActions actions = new BattleActions(battle, selected);
    return battle.skillsOf(selected).stream()
        .map(
            skill ->
                possible(
                    label(skill),
                    battle.canUse(selected, skill),
                    () -> aim(actions.cast(skill))))
        .toList();
  }

  private List<Entry> itemEntries() {
    BattleActions actions = new BattleActions(battle, selected);
    PartyBag bag = world.bag();
    return battleItems().stream()
        .map(item -> entry(item.name() + "  x" + bag.count(item), () -> aim(actions.use(item))))
        .toList();
  }

  private List<ItemDefinition> battleItems() {
    return world.bag().items().stream()
        .filter(item -> item.kind() == ItemKind.CONSUMABLE || item.kind() == ItemKind.BATTLE)
        .toList();
  }

  /** Opens the hero's spells or items. */
  private void openList(Mode list) {
    actionIndex = menuIndex;
    mode = list;
    menuIndex = 0;
  }

  private void report(BattleEvent event) {
    describe(event).ifPresent(log::add);
    while (log.size() > LOG_LINES) {
      log.remove();
    }
  }

  private Optional<String> describe(BattleEvent event) {
    String actor = event.actor() == null ? "" : battle.unit(event.actor()).name();
    String target = event.target() == null ? "" : battle.unit(event.target()).name();
    return Optional.ofNullable(
        switch (event.type()) {
          case PHASE_STARTED ->
              event.team() == Team.HEROES ? "Round " + event.amount() : null;
          case MOVED, HIT -> null;
          case TRAMPLED -> actor + " tramples those around " + target;
          case SKILL_USED -> actor + " uses " + event.detail();
          case MISSED -> actor + " misses " + target;
          case EVADED -> target + " evades " + actor;
          case BLOCKED -> target + " blocks " + actor;
          case CRITICAL_HIT -> actor + " lands a critical hit!";
          case DAMAGED ->
              actor + " takes " + event.amount() + (target.isEmpty() ? "" : " from " + event.detail());
          case HEALED -> target + " recovers " + event.amount();
          case RESTORED -> target + " recovers " + event.amount() + " RP";
          case DRAINED -> actor + " drains " + event.amount();
          case ITEM_USED -> actor + " uses " + event.detail();
          case STOLEN -> actor + " steals " + event.detail();
          case STEAL_FAILED -> actor + " fails to steal from " + target;
          case STATUS_APPLIED -> target + ": " + event.detail();
          case STATUS_RESISTED -> target + " resists " + event.detail();
          case STATUS_ENDED -> actor + ": " + event.detail() + " ends";
          case DEFEATED -> actor + " falls";
        });
  }

  private void draw() {
    canvas.begin();
    lookAtTheAction();
    view.tiles();
    if (!playback.busy()) {
      drawHighlights();
    }
    for (Npc npc : world.bystanders(enemies)) {
      view.figure(
          world.lookOf(npc),
          npc.pos().x(),
          npc.pos().y(),
          Direction.DOWN,
          FigureSheets.STANDING,
          Color.WHITE);
    }
    // From back to front, since large figures reach over the tiles above them.
    battle.getUnits().stream()
        .filter(unit -> playback.figure(unit).isVisible())
        .sorted(Comparator.comparingDouble(unit -> playback.figure(unit).getY()))
        .forEach(this::drawUnit);
    battle.getUnits().stream().map(playback::figure).forEach(this::drawImpact);
    playback.drawPopups(view);
    if (mode == Mode.AIM && !playback.busy()) {
      drawForecasts();
    }
    if (mode != Mode.OVER && !playback.busy()) {
      view.cursor(cursor);
    }
    drawInfo();
    drawLog();
    if (inMenu() && !playback.busy()) {
      List<String> labels = menuEntries().stream().map(Entry::label).toList();
      canvas.menu(labels, menuIndex, Canvas.WIDTH - 200, Canvas.HEIGHT - 10);
    } else if (mode == Mode.OVER) {
      drawResult();
    }
    canvas.end();
  }

  private void lookAtTheAction() {
    Optional<BattlePlayback.Figure> acting =
        battle.getUnits().stream().filter(playback::isActing).map(playback::figure).findFirst();
    if (acting.isPresent()) {
      view.lookAt(acting.get().getX(), acting.get().getY());
    } else {
      view.lookAt(cursor.x(), cursor.y());
    }
    view.shake(playback.shake());
  }

  private void drawHighlights() {
    if (mode == Mode.MOVE) {
      battle.reachable(selected).forEach(pos -> view.highlight(pos, MOVE_TILE));
    } else if (mode == Mode.AIM) {
      Set<GridPos> area = inRange(cursor) ? aimed.area(cursor) : Set.of();
      for (int y = 0; y < map.height(); y++) {
        for (int x = 0; x < map.width(); x++) {
          GridPos pos = GridPos.of(x, y);
          if (area.contains(pos)) {
            view.highlight(pos, AREA_TILE);
          } else if (inRange(pos)) {
            view.highlight(pos, RANGE_TILE);
          }
        }
      }
    }
  }

  private void drawUnit(Combatant unit) {
    BattlePlayback.Figure figure = playback.figure(unit);
    boolean waiting =
        unit.getTeam() == battle.getActiveTeam() && !unit.canAct() && !playback.isActing(unit);
    boolean striking = figure.getPose() == FigureSheets.ATTACKING;
    Direction facing = figure.getFacing();
    float lunge = striking ? LUNGE : 0;
    float x = figure.getX() + facing.getDx() * lunge + figure.recoilX();
    float y = figure.getY() + facing.getDy() * lunge + figure.recoilY();
    Color team = unit.getTeam() == Team.HEROES ? HERO : Color.SCARLET;
    view.figure(
        unit.getDefinition().id(),
        x,
        y,
        facing,
        figure.getPose(),
        waiting && !striking ? DONE : Color.WHITE);
    if (figure.isFlashing()) {
      view.flash(unit.getDefinition().id(), x, y, facing, figure.getPose());
    }
    view.facing(figure.getX(), figure.getY(), facing, team);
    view.healthBar(figure.getX(), figure.getY(), figure.getHealth(), unit.getMaxHealth(), team);
  }

  private void drawImpact(BattlePlayback.Figure figure) {
    if (figure.getImpact() != null) {
      view.impact(figure.getImpact(), figure.impactFrame(), figure.getX(), figure.getY());
    }
  }

  /** What the aimed action would do, above everyone it would hit. */
  private void drawForecasts() {
    if (!inRange(cursor)) {
      return;
    }
    for (Combatant target : aimed.targets(cursor)) {
      view.tag(
          aimed.shortForecast(target),
          target.getPosition().x(),
          target.getPosition().y(),
          Color.WHITE);
    }
  }

  private void drawInfo() {
    battle
        .unitAt(cursor)
        .filter(_ -> !playback.busy())
        .ifPresent(
            unit -> {
              String line =
                  "%s   HP %d/%d   RP %d/%d   Move %d   Def %d"
                      .formatted(
                          unit.name(),
                          unit.getHealth(),
                          unit.getMaxHealth(),
                          unit.getResource(),
                          unit.getMaxResource(),
                          unit.getStats().move(),
                          unit.getStats().defence() + unit.getDefinition().armor());
              canvas.panel(6, 6, 420, INFO_HEIGHT - 12f);
              canvas.text(line, 14, 12, Color.WHITE);
              Optional<String> preview = preview(unit);
              canvas.text(preview.orElse(condition(unit)), 14, 30, Color.GOLD);
              if (preview.isEmpty()) {
                canvas.right(statuses(unit, true), 418, 30, Color.SKY);
              }
            });
  }

  /** What the aimed action would do to the unit. */
  private Optional<String> preview(Combatant target) {
    return mode == Mode.AIM && inRange(cursor) && aimed.targets(cursor).contains(target)
        ? Optional.of(aimed.forecast(target))
        : Optional.empty();
  }

  private void drawLog() {
    int height = LOG_LINES * Canvas.LINE + 14;
    canvas.panel(6, Canvas.HEIGHT - height - 6f, 400, height);
    int y = Canvas.HEIGHT - height + 2;
    for (String line : log) {
      canvas.text(line, 14, y, Color.LIGHT_GRAY);
      y += Canvas.LINE;
    }
  }

  private void drawResult() {
    canvas.panel(100, 170, 440, 122);
    if (rewards == null) {
      canvas.centered("Defeat", 320, 185, Color.SCARLET);
      String next = "Enter starts a new game";
      if (arena) {
        next = "Enter goes back to the arena";
      } else if (enemies.exhibition()) {
        next = "Enter leaves the ring";
      } else if (game.isDebugging()) {
        next = "Enter goes back to debug mode";
      } else if (game.hasSave()) {
        next = "Enter loads your last save";
      }
      canvas.centered(next, 320, 235, Color.LIGHT_GRAY);
      return;
    }
    canvas.centered("Victory in round " + battle.getRound(), 320, 185, Color.GOLD);
    canvas.centered(
        "%d experience, %,d %s"
            .formatted(rewards.experience(), rewards.money(), world.getContent().currency()),
        320,
        207,
        Color.WHITE);
    if (!rewards.levelUps().isEmpty()) {
      List<String> heroes =
          rewards.levelUps().stream().map(up -> up.name() + " +" + up.skillPoints()).toList();
      canvas.centered(
          "Level up, skill points: " + String.join(", ", heroes), 320, 229, Color.LIME);
    }
    if (!rewards.items().isEmpty()) {
      canvas.centered("Found: " + String.join(", ", rewards.items()), 320, 249, Color.SKY);
    }
    canvas.centered("Enter", 320, 270, Color.LIGHT_GRAY);
  }

  /** The first of the tiles with the most targets, or the other one if there are none at all. */
  static GridPos bestAim(List<GridPos> tiles, ToIntFunction<GridPos> targets, GridPos otherwise) {
    GridPos best = otherwise;
    int most = 0;
    for (GridPos pos : tiles) {
      int count = targets.applyAsInt(pos);
      if (count > most) {
        best = pos;
        most = count;
      }
    }
    return best;
  }

  private static Entry entry(String label, Runnable choose) {
    return Entry.builder().label(label).choose(choose).build();
  }

  /** An entry that does nothing, and says so, unless it is possible. */
  private static Entry possible(String label, boolean possible, Runnable choose) {
    return possible ? entry(label, choose) : entry(label + "  (can't)", () -> {});
  }

  private static String label(Skill skill) {
    String level = skill.level() > 1 ? " " + skill.level() : "";
    return "%s%s  %d RP".formatted(skill.name(), level, skill.cost());
  }

  private static String statuses(Combatant unit, boolean buffs) {
    return unit.statuses().keySet().stream()
        .filter(status -> status.buff() == buffs)
        .map(StatusDefinition::name)
        .collect(Collectors.joining(", "));
  }

  /** What kind of being an enemy is and what ails it, as in "Steel | Blazing". */
  private static String condition(Combatant unit) {
    String kind =
        unit.getDefinition().properties().stream()
            .filter(property -> property != Property.HERO)
            .sorted()
            .map(Property::getLabel)
            .collect(Collectors.joining(", "));
    String trample = unit.getDefinition().tramplePercent() > 0 ? "Tramples" : "";
    return Stream.of(kind, trample, statuses(unit, false))
        .filter(part -> !part.isEmpty())
        .collect(Collectors.joining(" | "));
  }
}
