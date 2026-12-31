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

  private static final float ENEMY_PAUSE = 0.6f;
  private static final int LOG_LINES = 5;
  private static final int PANEL_HEIGHT = 150;
  private static final int MENU_ATTACK = 0;
  private static final Color MOVE_TILE = new Color(0x4f7fd480);
  private static final Color RANGE_TILE = new Color(0xd4704f80);
  private static final Color AREA_TILE = new Color(0xf0d060a0);

  private final RpgGame game;
  private final World world;
  private final Canvas canvas;
  private final GameMap map;
  private final MapView view;
  private final List<EnemyGroup> groups;
  private final Battle battle;
  private final BattleAi ai;
  private final Map<String, SkillDefinition> skills;
  private final Deque<String> log = new ArrayDeque<>();

  private Mode mode = Mode.BROWSE;
  private GridPos cursor;
  private Combatant selected;
  private int menuIndex;

  /** The skill being aimed, or null for a basic attack. */
  private SkillDefinition aimed;

  private float pause;
  private Rewards rewards;

  BattleScreen(RpgGame game, List<EnemyGroup> groups) {
    this.game = game;
    this.world = game.getWorld();
    this.canvas = game.getCanvas();
    this.map = world.map();
    this.view = new MapView(canvas, map, PANEL_HEIGHT);
    this.groups = groups;
    this.battle = world.startBattle(groups);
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
    if (mode == Mode.OVER) {
      updateOver();
    } else if (battle.outcome() != Outcome.ONGOING) {
      finish();
    } else if (battle.getActiveTeam() == Team.ENEMIES) {
      updateEnemies(delta);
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
    if (battle.outcome() == Outcome.WON) {
      game.explore();
    } else {
      game.retry();
    }
  }

  private void finish() {
    mode = Mode.OVER;
    if (battle.outcome() == Outcome.WON) {
      rewards = world.finishBattle(battle, groups);
    }
  }

  private void updateEnemies(float delta) {
    pause -= delta;
    if (pause > 0) {
      return;
    }
    Optional<Combatant> next =
        battle.living(Team.ENEMIES).stream().filter(Combatant::canAct).findFirst();
    if (next.isPresent()) {
      report(ai.takeTurn(battle, next.get()));
      cursor = next.get().getPosition();
      pause = ENEMY_PAUSE;
    } else {
      endPhase();
    }
  }

  private void endPhase() {
    report(battle.endPhase());
    mode = Mode.BROWSE;
    selected = null;
    pause = ENEMY_PAUSE;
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
    if (mode == Mode.AIM) {
      mode = Mode.MENU;
    } else {
      mode = Mode.BROWSE;
      selected = null;
    }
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
          report(battle.move(selected, cursor));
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
        cancel();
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
      report(battle.cast(selected, aimed, cursor));
    } else {
      Optional<Combatant> target = enemyAtCursor();
      if (target.isEmpty()) {
        return;
      }
      report(battle.attack(selected, target.get()));
    }
    mode = Mode.BROWSE;
    selected = null;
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

  private void report(List<BattleEvent> events) {
    for (BattleEvent event : events) {
      describe(event).ifPresent(log::add);
    }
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
    view.lookAt(cursor.x(), cursor.y());
    view.tiles();
    drawHighlights();
    for (Npc npc : world.npcs()) {
      view.figure(npc.pos().x(), npc.pos().y(), Direction.DOWN, MapView.VILLAGER);
    }
    for (Team team : Team.values()) {
      battle.living(team).forEach(this::drawUnit);
    }
    if (mode != Mode.OVER) {
      view.cursor(cursor);
    }
    drawInfo();
    drawLog();
    if (mode == Mode.MENU) {
      canvas.menu(menuEntries(), menuIndex, Canvas.WIDTH - 200, Canvas.HEIGHT - 10);
    } else if (mode == Mode.OVER) {
      drawResult();
    }
    canvas.end();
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
    GridPos pos = unit.getPosition();
    Color color = MapView.colorOf(unit.getTeam(), unit.getDefinition().resourceSource());
    boolean waiting = unit.getTeam() == battle.getActiveTeam() && !unit.canAct();
    view.figure(
        pos.x(), pos.y(), unit.getFacing(), waiting ? color.cpy().lerp(Color.GRAY, 0.6f) : color);
    view.bar(pos, unit.getHealth(), unit.getMaxHealth(), Color.SCARLET);
  }

  private void drawInfo() {
    battle
        .unitAt(cursor)
        .ifPresent(
            unit -> {
              String line =
                  "%s   HP %d/%d   RP %d/%d"
                      .formatted(
                          unit.name(),
                          unit.getHealth(),
                          unit.getMaxHealth(),
                          unit.getResource(),
                          unit.getMaxResource());
              String statuses =
                  unit.statuses().keySet().stream()
                      .map(StatusDefinition::name)
                      .collect(Collectors.joining(", "));
              canvas.panel(6, 6, 330, 44);
              canvas.text(line, 14, 12, Color.WHITE);
              canvas.text(preview(unit).orElse(statuses), 14, 30, Color.GOLD);
            });
  }

  /** What a basic attack on the unit would do, while aiming one. */
  private Optional<String> preview(Combatant target) {
    if (mode != Mode.AIM
        || aimed != null
        || target.getTeam() != Team.ENEMIES
        || !inRange(target.getPosition())) {
      return Optional.empty();
    }
    int damage = battle.basicDamage(selected, target);
    return Optional.of(
        switch (AttackAngle.of(
            selected.getPosition(), target.getPosition(), target.getFacing())) {
          case BACK -> "From behind: " + damage + " damage, always hits";
          case SIDE -> "From the side: " + damage + " damage, can miss";
          case FRONT -> "From the front: " + damage + " damage, can miss or be evaded";
        });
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
      String next = game.hasSave() ? "Enter loads your last save" : "Enter starts a new game";
      canvas.centered(next, 320, 235, Color.LIGHT_GRAY);
      return;
    }
    canvas.centered("Victory", 320, 185, Color.GOLD);
    canvas.centered(rewards.experience() + " experience", 320, 207, Color.WHITE);
    if (!rewards.levelUps().isEmpty()) {
      canvas.centered(
          "Level up: " + String.join(", ", rewards.levelUps()), 320, 229, Color.LIME);
    }
    canvas.centered("Enter", 320, 250, Color.LIGHT_GRAY);
  }
}
