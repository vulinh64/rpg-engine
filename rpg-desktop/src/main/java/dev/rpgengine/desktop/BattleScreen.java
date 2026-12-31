package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.battle.AttackAngle;
import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleAi;
import dev.rpgengine.core.battle.BattleEvent;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Outcome;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.Rewards;
import dev.rpgengine.core.world.World;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** The player's side of a battle, on the map where it broke out. */
final class BattleScreen extends ScreenAdapter {

  private enum Mode {
    BROWSE,
    MOVE,
    MENU,
    AIM,
    OVER
  }

  /** How much faster events play while confirm is held. */
  private static final int FAST = 4;

  private static final int LOG_LINES = 5;
  private static final int PANEL_HEIGHT = 150;
  private static final int MENU_ATTACK = 0;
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
  private final GameMap map;
  private final MapView view;
  private final EnemyGroup enemies;
  private final Battle battle;
  private final BattlePlayback playback;
  private final BattleAi ai;
  private final Map<String, SkillDefinition> skills;
  private final Deque<String> log = new ArrayDeque<>();

  private Mode mode = Mode.BROWSE;
  private GridPos cursor;
  private Combatant selected;
  private int menuIndex;

  /** The skill being aimed, or null for a basic attack. */
  private SkillDefinition aimed;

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
    this.view = new MapView(game, map, PANEL_HEIGHT);
    this.enemies = enemies;
    this.battle = world.startBattle(enemies);
    this.playback = new BattlePlayback(battle, this::report);
    this.skills = world.getContent().skillsById();
    this.ai = new BattleAi(skills, map, Dice.random());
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
    if (mode == Mode.MENU) {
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
      case AIM -> mode = Mode.MENU;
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
      case BROWSE ->
          battle
              .unitAt(cursor)
              .filter(unit -> unit.getTeam() == Team.HEROES && unit.canAct())
              .ifPresent(
                  unit -> {
                    selected = unit;
                    if (unit.canMove()) {
                      mode = Mode.MOVE;
                    } else {
                      openMenu();
                    }
                  });
      case MOVE -> {
        if (battle.reachable(selected).contains(cursor)) {
          playback.play(battle.move(selected, cursor));
          openMenu();
        }
      }
      case AIM -> act();
      case MENU, OVER -> {
        // Handled elsewhere.
      }
    }
  }

  private void openMenu() {
    mode = Mode.MENU;
    menuIndex = MENU_ATTACK;
    cursor = selected.getPosition();
  }

  private void updateMenu() {
    List<SkillDefinition> known = knownSkills();
    int turnIndex = known.size() + 1;
    menuIndex = Keys.select(menuIndex, menuEntries().size());
    if (Keys.cancel()) {
      cancel();
    } else if (Keys.confirm()) {
      if (menuIndex == MENU_ATTACK) {
        aim(null);
      } else if (menuIndex < turnIndex) {
        SkillDefinition skill = known.get(menuIndex - 1);
        if (battle.canUse(selected, skill)) {
          aim(skill);
        }
      } else if (menuIndex == turnIndex) {
        battle.face(selected, selected.getFacing().clockwise());
      } else {
        battle.finish(selected);
        deselect();
      }
    }
  }

  private void aim(SkillDefinition skill) {
    aimed = skill;
    mode = Mode.AIM;
    // Start on something worth hitting, so most attacks need no aiming at all.
    cursor =
        battle.living(Team.ENEMIES).stream()
            .map(Combatant::getPosition)
            .filter(_ -> skill == null || skill.target() == SkillTarget.ENEMY)
            .filter(this::inRange)
            .findFirst()
            .orElse(selected.getPosition());
  }

  private void act() {
    if (!inRange(cursor)) {
      return;
    }
    if (aimed != null) {
      if (battle.targetsOf(selected, aimed, center()).isEmpty()) {
        return;
      }
      playback.play(battle.cast(selected, aimed, cursor));
    } else {
      Optional<Combatant> target = enemyAtCursor();
      if (target.isEmpty()) {
        return;
      }
      playback.play(battle.attack(selected, target.get()));
    }
    deselect();
  }

  private Optional<Combatant> enemyAtCursor() {
    return battle.unitAt(cursor).filter(unit -> unit.getTeam() == Team.ENEMIES);
  }

  private boolean inRange(GridPos pos) {
    int range = aimed == null ? selected.getDefinition().attackRange() : aimed.range();
    return selected.getPosition().distanceTo(pos) <= range;
  }

  private GridPos center() {
    return aimed.target() == SkillTarget.SELF ? selected.getPosition() : cursor;
  }

  private List<SkillDefinition> knownSkills() {
    return selected.getDefinition().skills().stream().map(skills::get).toList();
  }

  private List<String> menuEntries() {
    List<String> entries = new ArrayList<>();
    entries.add("Attack");
    for (SkillDefinition skill : knownSkills()) {
      String note = battle.canUse(selected, skill) ? "" : "  (can't)";
      entries.add(skill.name() + "  " + skill.cost() + note);
    }
    entries.add("Turn");
    entries.add("Wait");
    return entries;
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
              Team.HEROES.name().equals(event.detail()) ? "Round " + event.amount() : null;
          case MOVED, HIT -> null;
          case SKILL_USED -> actor + " uses " + event.detail();
          case MISSED -> actor + " misses " + target;
          case EVADED -> target + " evades " + actor;
          case CRITICAL_HIT -> actor + " lands a critical hit!";
          case DAMAGED ->
              actor + " takes " + event.amount() + (target.isEmpty() ? "" : " from " + event.detail());
          case HEALED -> target + " recovers " + event.amount();
          case DRAINED -> actor + " drains " + event.amount();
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
    for (Npc npc : world.npcs()) {
      view.figure(
          npc.id(),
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
    if (mode == Mode.MENU && !playback.busy()) {
      canvas.menu(menuEntries(), menuIndex, Canvas.WIDTH - 200, Canvas.HEIGHT - 10);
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
      for (int y = 0; y < map.height(); y++) {
        for (int x = 0; x < map.width(); x++) {
          GridPos pos = GridPos.of(x, y);
          if (aimed != null && inRange(cursor) && pos.distanceTo(center()) <= aimed.radius()) {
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
    List<Combatant> targets =
        aimed == null
            ? enemyAtCursor().stream().toList()
            : battle.targetsOf(selected, aimed, center());
    for (Combatant target : targets) {
      view.tag(
          shortForecast(target), target.getPosition().x(), target.getPosition().y(), Color.WHITE);
    }
  }

  private String shortForecast(Combatant target) {
    if (aimed == null) {
      return "-%d  %d%%"
          .formatted(battle.basicDamage(selected, target), battle.hitChance(selected, target));
    }
    if (!aimed.damage().isEmpty()) {
      return "-" + battle.skillDamage(aimed, target);
    }
    if (aimed.heal() > 0) {
      return "+" + Math.min(aimed.heal(), target.getMaxHealth() - target.getHealth());
    }
    return battle.statusChances(aimed, target).values().stream()
        .map(chance -> chance + "%")
        .collect(Collectors.joining(" "));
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
              String statuses =
                  unit.statuses().keySet().stream()
                      .map(StatusDefinition::name)
                      .collect(Collectors.joining(", "));
              canvas.panel(6, 6, 420, 44);
              canvas.text(line, 14, 12, Color.WHITE);
              canvas.text(preview(unit).orElse(statuses), 14, 30, Color.GOLD);
            });
  }

  /** What the aimed action would do to the unit. */
  private Optional<String> preview(Combatant target) {
    if (mode != Mode.AIM || !inRange(cursor)) {
      return Optional.empty();
    }
    if (aimed != null) {
      return battle.targetsOf(selected, aimed, center()).contains(target)
          ? Optional.of(skillPreview(target))
          : Optional.empty();
    }
    if (target.getTeam() != Team.ENEMIES) {
      return Optional.empty();
    }
    String side =
        switch (AttackAngle.of(
            selected.getPosition(), target.getPosition(), target.getFacing())) {
          case BACK -> "From behind";
          case SIDE -> "From the side";
          case FRONT -> "From the front";
        };
    int damage = battle.basicDamage(selected, target);
    return Optional.of(
        "%s: %s, %d%% to hit"
            .formatted(side, damageText(damage, target), battle.hitChance(selected, target)));
  }

  private String skillPreview(Combatant target) {
    List<String> effects = new ArrayList<>();
    if (!aimed.damage().isEmpty()) {
      effects.add(damageText(battle.skillDamage(aimed, target), target));
    }
    if (aimed.heal() > 0) {
      effects.add("heals " + aimed.heal());
    }
    battle
        .statusChances(aimed, target)
        .forEach((status, chance) -> effects.add(status + " " + chance + "%"));
    return aimed.name() + ": " + String.join(", ", effects);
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
    canvas.panel(170, 170, 300, 100);
    if (rewards == null) {
      canvas.centered("Defeat", 320, 185, Color.SCARLET);
      String next = "Enter starts a new game";
      if (arena) {
        next = "Enter goes back to the arena";
      } else if (game.hasSave()) {
        next = "Enter loads your last save";
      }
      canvas.centered(next, 320, 235, Color.LIGHT_GRAY);
      return;
    }
    canvas.centered("Victory in round " + battle.getRound(), 320, 185, Color.GOLD);
    canvas.centered(rewards.experience() + " experience", 320, 207, Color.WHITE);
    if (!rewards.levelUps().isEmpty()) {
      canvas.centered(
          "Level up: " + String.join(", ", rewards.levelUps()), 320, 229, Color.LIME);
    }
    canvas.centered("Enter", 320, 250, Color.LIGHT_GRAY);
  }

  private static String damageText(int damage, Combatant target) {
    return damage + " damage" + (damage >= target.getHealth() ? " (defeats)" : "");
  }
}
