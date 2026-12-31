package dev.rpgengine.core.world;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Outcome;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Pathfinder;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.save.SaveException;
import dev.rpgengine.core.save.SaveGame;
import dev.rpgengine.core.script.ScriptRunner;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Exploring the maps: walking, talking, and getting into and out of battles. */
@RequiredArgsConstructor
public final class World {

  private static final int PLACEMENT_STEPS = 12;

  @Getter private final GameContent content;
  @Getter private final GameState state;
  private final Dice dice;

  public static World newGame(GameContent content, Dice dice) {
    GameContent.Start start = content.start();
    List<PartyMember> party =
        start.party().stream()
            .map(id -> new PartyMember(content.unit(id), start.level(), content.levelCap()))
            .toList();
    return new World(content, new GameState(party, start.map(), start.pos()), dice);
  }

  /** Continues a saved game, or refuses a save that doesn't fit the game data. */
  public static World restore(GameContent content, SaveGame save, Dice dice) throws SaveException {
    return new World(content, Snapshot.restore(content, save), dice);
  }

  static String deadKey(Npc npc) {
    return "dead:" + npc.id();
  }

  static String drainedKey(Npc npc) {
    return "drained:" + npc.id();
  }

  /** The game as it is now. Conversations and battles in progress are not part of it. */
  public SaveGame save() {
    return Snapshot.of(state);
  }

  public GameMap map() {
    return content.map(state.getMapId());
  }

  public List<Npc> npcs() {
    return map().npcs().stream().filter(npc -> !state.isOn(deadKey(npc))).toList();
  }

  public List<EnemyGroup> enemies() {
    return map().enemies().stream().filter(group -> !state.isOn(defeatedKey(group))).toList();
  }

  /** Turns the party and walks one tile if it is free. */
  public boolean step(Direction direction) {
    state.setFacing(direction);
    GridPos next = state.getPosition().step(direction);
    if (!free(next)) {
      return false;
    }
    state.setPosition(next);
    return true;
  }

  public Optional<Npc> facedNpc() {
    GridPos faced = state.getPosition().step(state.getFacing());
    return npcs().stream().filter(npc -> npc.pos().equals(faced)).findFirst();
  }

  /** The script the character runs now: its last page whose condition holds. */
  public Optional<ScriptRunner> talkTo(Npc npc) {
    return npc.pages().reversed().stream()
        .filter(page -> page.active(state))
        .findFirst()
        .map(page -> new ScriptRunner(page.commands(), state));
  }

  public Feeding feedOn(Npc npc) {
    return new Feeding(npc, state);
  }

  public void warp(String mapId, GridPos pos) {
    state.setMapId(content.map(mapId).id());
    state.setPosition(pos);
  }

  /**
   * Groups attacking the party where it stands: the first one that can walk up to it within its
   * radius, and every group standing close enough to that one to join. Walls keep enemies away.
   */
  public List<EnemyGroup> attackers() {
    for (EnemyGroup group : enemies()) {
      if (reaches(group)) {
        return enemies().stream()
            .filter(other -> other.pos().distanceTo(group.pos()) <= group.aggroRadius())
            .toList();
      }
    }
    return List.of();
  }

  /** Sets up a battle on the current map, with both sides spread around where they stand. */
  public Battle startBattle(List<EnemyGroup> groups) {
    Set<GridPos> taken = new HashSet<>();
    npcs().forEach(npc -> taken.add(npc.pos()));
    enemies().stream()
        .filter(group -> !groups.contains(group))
        .forEach(group -> taken.add(group.pos()));
    Set<GridPos> blocked = Set.copyOf(taken);

    GridPos enemyCenter = groups.getFirst().pos();
    List<Combatant> units = new ArrayList<>();
    for (PartyMember member : state.getParty()) {
      GridPos pos = place(state.getPosition(), taken);
      units.add(
          Combatant.builder()
              .id(member.getDefinition().id())
              .definition(member.getDefinition())
              .team(Team.HEROES)
              .stats(member.stats())
              .position(pos)
              .facing(Direction.towards(pos, enemyCenter))
              .health(member.getHealth())
              .resource(member.getResource())
              .build());
    }
    for (EnemyGroup group : groups) {
      for (int i = 0; i < group.units().size(); i++) {
        UnitDefinition definition = content.unit(group.units().get(i));
        GridPos pos = place(group.pos(), taken);
        units.add(
            Combatant.builder()
                .id(group.id() + "#" + (i + 1))
                .definition(definition)
                .team(Team.ENEMIES)
                .stats(definition.growth().at(group.level(), content.levelCap()))
                .position(pos)
                .facing(Direction.towards(pos, state.getPosition()))
                .build());
      }
    }
    return new Battle(
        pos -> map().walkable(pos) && !blocked.contains(pos), units, content.statusesById(), dice);
  }

  /** Applies a won battle: heroes keep their condition, everyone gains the full experience. */
  public Rewards finishBattle(Battle battle, List<EnemyGroup> groups) {
    if (battle.outcome() != Outcome.WON) {
      throw new IllegalStateException("Only a won battle brings rewards");
    }
    groups.forEach(group -> state.setSwitch(defeatedKey(group), true));
    int experience =
        battle.getUnits().stream()
            .filter(unit -> unit.getTeam() == Team.ENEMIES)
            .mapToInt(unit -> unit.getDefinition().experience())
            .sum();
    List<String> levelUps = new ArrayList<>();
    for (PartyMember member : state.getParty()) {
      Combatant unit = battle.unit(member.getDefinition().id());
      member.recover(unit.getHealth(), unit.getResource());
      if (member.gainExperience(experience, content.experience()) > 0) {
        levelUps.add(member.getDefinition().name());
      }
    }
    return Rewards.builder().experience(experience).levelUps(levelUps).build();
  }

  private boolean free(GridPos pos) {
    return map().walkable(pos)
        && npcs().stream().noneMatch(npc -> npc.pos().equals(pos))
        && enemies().stream().noneMatch(group -> group.pos().equals(pos));
  }

  private boolean reaches(EnemyGroup group) {
    return Pathfinder.path(
            group.pos(), pos -> pos.distanceTo(state.getPosition()) <= 1, this::free)
        .filter(path -> path.size() < group.aggroRadius())
        .isPresent();
  }

  /** The free tile nearest to the center, which is then marked as taken. */
  private GridPos place(GridPos center, Set<GridPos> taken) {
    GridPos spot =
        Pathfinder.reachable(center, PLACEMENT_STEPS, map()::walkable).keySet().stream()
            .filter(pos -> !taken.contains(pos))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No room for a battle at " + center));
    taken.add(spot);
    return spot;
  }

  private static String defeatedKey(EnemyGroup group) {
    return "defeated:" + group.id();
  }
}
