package dev.rpgengine.core.world;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Outcome;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Pathfinder;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.save.SaveException;
import dev.rpgengine.core.save.SaveGame;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.ScriptRunner;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Getter;

/** Exploring the maps: walking, talking, and getting into and out of battles. */
public final class World {

  private static final int PLACEMENT_STEPS = 12;

  @Getter private final GameContent content;
  @Getter private final GameState state;
  private final Dice dice;

  /** Where the party was before its last step on this map, or null. No enemy reaches it there. */
  private GridPos retreat;

  /** Tiles walked since the party last regenerated. */
  private int steps;

  World(GameContent content, GameState state, Dice dice) {
    this.content = content;
    this.state = state;
    this.dice = dice;
    state.setQuests(new QuestLog(content, state));
    visit();
  }

  public static World newGame(GameContent content, Dice dice) {
    GameContent.Start start = content.start();
    GameState state =
        new GameState(party(content, start.level()), start.map(), start.pos());
    start.items().forEach(state.getInventory()::add);
    state.addMoney(start.money());
    return new World(content, state, dice);
  }

  /** Continues a saved game, or refuses a save that doesn't fit the game data. */
  public static World restore(GameContent content, SaveGame save, Dice dice) throws SaveException {
    return new World(content, Snapshot.restore(content, save), dice);
  }

  /** The starting heroes at any level, in full health. */
  static List<PartyMember> party(GameContent content, int level) {
    List<PartyMember> party =
        content.start().party().stream()
            .map(
                id ->
                    new PartyMember(
                        content.unit(id),
                        level,
                        content.skillsById(),
                        content.levelCap(),
                        content.skillPoints()))
            .toList();
    for (PartyMember member : party) {
      member
          .getDefinition()
          .equipment()
          .forEach((slot, item) -> member.equip(content.itemsById().get(item), slot));
      member.rest();
    }
    return party;
  }

  /** Takes a beaten group off the map. Scripts can always tell that it was beaten once. */
  static void remove(EnemyGroup group, GameState state) {
    state.setSwitch(StateKey.DEFEATED.of(group.id()), true);
    state.setSwitch(StateKey.GONE.of(group.id()), true);
  }

  /** The game as it is now. Conversations and battles in progress are not part of it. */
  public SaveGame save() {
    return Snapshot.of(state);
  }

  public GameMap map() {
    return content.map(state.getMapId());
  }

  public List<Npc> npcs() {
    return map().npcs();
  }

  /** Who stays on the battlefield, in everyone's way. Fights for show have the ring to themselves. */
  public List<Npc> bystanders(EnemyGroup group) {
    return group.exhibition() ? List.of() : npcs();
  }

  public List<EnemyGroup> enemies() {
    return map().enemies().stream()
        .filter(
            group ->
                !state.isOn((group.once() ? StateKey.DEFEATED : StateKey.GONE).of(group.id())))
        .toList();
  }

  /** Turns the party and walks one tile if it is free. */
  public boolean step(Direction direction) {
    state.setFacing(direction);
    GridPos next = state.getPosition().step(direction);
    if (!free(next)) {
      return false;
    }
    retreat = state.getPosition();
    state.setPosition(next);
    steps++;
    state.getParty().forEach(member -> member.walk(dice));
    if (steps == PartyMember.STEPS_PER_TURN) {
      steps = 0;
      state.getParty().forEach(PartyMember::regenerate);
    }
    return true;
  }

  /** The character in front of the party, also behind a counter. */
  public Optional<Npc> facedNpc() {
    GridPos next = state.getPosition().step(state.getFacing());
    GridPos faced = map().isCounter(next) ? next.step(state.getFacing()) : next;
    return npcs().stream().filter(npc -> npc.pos().equals(faced)).findFirst();
  }

  /** The script the character runs now: its last page whose condition holds. */
  public Optional<ScriptRunner> talkTo(Npc npc) {
    return activePage(npc).map(page -> new ScriptRunner(page.commands(), state));
  }

  /** The id of what the character looks like now. */
  public String lookOf(Npc npc) {
    return activePage(npc).map(ScriptPage::look).orElse(npc.id());
  }

  public PartyBag bag() {
    return new PartyBag(content, state, dice);
  }

  public PartySkills skills() {
    return new PartySkills(content);
  }

  public Shop shop(List<String> stock) {
    return new Shop(content, state, bag(), stock);
  }

  public Colosseum colosseum(Command.Colosseum rules) {
    return new Colosseum(content, state, rules);
  }

  /** Moves the party. Beaten groups are back if it comes from another map. */
  public void warp(String mapId, GridPos pos) {
    boolean entered = !mapId.equals(state.getMapId());
    state.setMapId(content.map(mapId).id());
    state.setPosition(pos);
    retreat = null;
    visit();
    if (entered) {
      map().enemies().stream()
          .filter(group -> !group.once() && state.isOn(StateKey.GONE.of(group.id())))
          .forEach(group -> bringBack(group, state));
    }
  }

  /** The map that stands for where the party is on the map of the world, if it is on there. */
  public Optional<GameMap> landmark() {
    return landmarkOf(map());
  }

  /** The map that stands for another one on the map of the world, which can be that map itself. */
  public Optional<GameMap> landmarkOf(GameMap map) {
    GameMap outer = map.within() == null ? map : content.map(map.within());
    return Optional.of(outer).filter(place -> place.landmark() != null);
  }

  /** Whether the party has been at a landmark, or inside of it. */
  public boolean visited(GameMap landmark) {
    return state.isOn(StateKey.VISITED.of(landmark.id()));
  }

  /** Leaves the map if the party stands on one of its exits. */
  public boolean takeExit() {
    Optional<Exit> exit =
        map().exits().stream()
            .filter(candidate -> candidate.pos().equals(state.getPosition()))
            .findFirst();
    exit.ifPresent(
        taken -> {
          warp(taken.map(), taken.to());
          if (taken.facing() != null) {
            state.setFacing(taken.facing());
          }
        });
    return exit.isPresent();
  }

  /**
   * The group attacking the party where it stands: the nearest one that can walk up to it within its
   * radius. Walls keep enemies away.
   */
  public Optional<EnemyGroup> attacker() {
    return enemies().stream()
        .flatMap(group -> stepsToParty(group).map(steps -> Map.entry(group, steps)).stream())
        .filter(entry -> entry.getValue() < entry.getKey().aggroRadius())
        .min(Map.Entry.comparingByValue(Comparator.naturalOrder()))
        .map(Map.Entry::getKey);
  }

  /**
   * Sets up a battle on the current map, with both sides spread around where they stand. Other
   * groups stay out of it and out of the way.
   */
  public Battle startBattle(EnemyGroup group) {
    Set<GridPos> taken = new HashSet<>();
    bystanders(group).forEach(npc -> taken.add(npc.pos()));
    Set<GridPos> blocked = Set.copyOf(taken);

    List<Combatant> units = new ArrayList<>();
    for (PartyMember member : state.getParty()) {
      GridPos pos = place(state.getPosition(), taken);
      units.add(
          Combatant.builder()
              .id(member.getDefinition().id())
              .definition(member.equipped())
              .team(Team.HEROES)
              .stats(member.stats())
              .position(pos)
              .facing(Direction.towards(pos, group.pos()))
              .health(member.getHealth())
              .resource(member.getResource())
              .statuses(member.statusesInBattle())
              .build());
    }
    for (int i = 0; i < group.units().size(); i++) {
      UnitDefinition definition = content.unit(group.units().get(i)).atLevel(group.level());
      Bonus passives = SkillDefinition.passives(levels(definition), content.skillsById());
      String id = unitId(group, i);
      GridPos pos = place(group.pos(), taken);
      units.add(
          Combatant.builder()
              .id(id)
              .definition(definition.with(passives))
              .team(Team.ENEMIES)
              .stats(definition.growth().at(group.level(), content.levelCap()).with(passives))
              .position(pos)
              .facing(Direction.towards(pos, state.getPosition()))
              .robbed(group.exhibition() || state.isOn(StateKey.ROBBED.of(id)))
              .build());
    }
    return Battle.builder()
        .terrain(pos -> map().walkable(pos) && !blocked.contains(pos))
        .units(units)
        .statuses(content.statusesById())
        .skills(content.skillsById())
        .items(content.itemsById())
        .inventory(state.getInventory())
        .dice(dice)
        .build();
  }

  public boolean canEscape(EnemyGroup group) {
    return !group.inescapable() && retreat != null;
  }

  /**
   * Leaves an undecided battle. The party steps back out of reach and keeps its condition; the
   * enemies recover, but what was stolen from them stays stolen.
   */
  public void escape(Battle battle, EnemyGroup group) {
    if (battle.outcome() != Outcome.ONGOING || !canEscape(group)) {
      throw new IllegalStateException("No escape from " + group.id());
    }
    state.getParty().forEach(member -> keepCondition(member, battle));
    battle.getUnits().stream()
        .filter(Combatant::isRobbed)
        .forEach(unit -> state.setSwitch(StateKey.ROBBED.of(unit.getId()), true));
    state.setPosition(retreat);
  }

  /**
   * Applies a won battle: heroes keep their condition, everyone gains the full experience, and the
   * enemies may leave items behind.
   */
  public Rewards finishBattle(Battle battle, EnemyGroup group) {
    if (battle.outcome() != Outcome.WON) {
      throw new IllegalStateException("Only a won battle brings rewards");
    }
    if (!group.exhibition()) {
      remove(group, state);
    }
    List<UnitDefinition> defeated =
        battle.getUnits().stream()
            .filter(unit -> unit.getTeam() == Team.ENEMIES)
            .map(Combatant::getDefinition)
            .toList();
    int experience = group.experience(defeated);
    int money = group.money(defeated);
    state.addMoney(money);
    List<LevelUp> levelUps = new ArrayList<>();
    for (PartyMember member : state.getParty()) {
      keepCondition(member, battle);
      int pointsBefore = member.getSkillPoints();
      if (member.gainExperience(experience, content.experience()) > 0) {
        levelUps.add(
            LevelUp.builder()
                .name(member.getDefinition().name())
                .level(member.getLevel())
                .skillPoints(member.getSkillPoints() - pointsBefore)
                .build());
      }
    }
    return Rewards.builder()
        .experience(experience)
        .money(money)
        .levelUps(levelUps)
        .items(group.exhibition() ? List.of() : collectDrops(defeated))
        .build();
  }

  /** After a lost fight for show the heroes get up again, barely. */
  public void loseExhibition(Battle battle, EnemyGroup group) {
    if (battle.outcome() != Outcome.LOST || !group.exhibition()) {
      throw new IllegalStateException("The game doesn't go on after " + group.id());
    }
    state.getParty().forEach(member -> keepCondition(member, battle));
  }

  private List<String> collectDrops(List<UnitDefinition> defeated) {
    List<String> found = new ArrayList<>();
    defeated.stream()
        .flatMap(unit -> unit.drops().stream())
        .filter(loot -> dice.chance(loot.chance()))
        .forEach(
            loot -> {
              state.getInventory().add(loot.item(), 1);
              found.add(content.itemsById().get(loot.item()).name());
            });
    return found;
  }

  private Optional<ScriptPage> activePage(Npc npc) {
    return npc.pages().reversed().stream().filter(page -> page.active(state)).findFirst();
  }

  private boolean free(GridPos pos) {
    return map().walkable(pos)
        && npcs().stream().noneMatch(npc -> npc.pos().equals(pos))
        && enemies().stream().noneMatch(group -> group.pos().equals(pos));
  }

  private static void keepCondition(PartyMember member, Battle battle) {
    Combatant unit = battle.unit(member.getDefinition().id());
    member.recover(unit.getHealth(), unit.getResource());
    member.leaveBattle(unit.statuses());
  }

  /** The group is there again, with everything it can be robbed of. */
  private static void bringBack(EnemyGroup group, GameState state) {
    state.setSwitch(StateKey.GONE.of(group.id()), false);
    for (int i = 0; i < group.units().size(); i++) {
      state.setSwitch(StateKey.ROBBED.of(unitId(group, i)), false);
    }
  }

  private static Map<String, Integer> levels(UnitDefinition unit) {
    return unit.skills().stream()
        .collect(Collectors.toMap(KnownSkill::skill, KnownSkill::level));
  }

  private static String unitId(EnemyGroup group, int index) {
    return group.id() + "#" + (index + 1);
  }

  private void visit() {
    landmark().ifPresent(map -> state.setSwitch(StateKey.VISITED.of(map.id()), true));
  }

  /** How far the group has to walk to stand next to the party, if it can. */
  private Optional<Integer> stepsToParty(EnemyGroup group) {
    return Pathfinder.path(
            group.pos(), pos -> pos.distanceTo(state.getPosition()) <= 1, this::free)
        .map(List::size);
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
}
