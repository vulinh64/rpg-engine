package dev.rpgengine.core.world;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Pathfinder;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.Dice;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/** A single battle with freely chosen sides, separate from any game in progress. */
@Builder
public record Arena(World world, EnemyGroup enemies) {

  /**
   * What to fight, and where.
   *
   * @param allSkills whether the heroes have mastered all their skills, the ultimate one included
   */
  @Builder
  public record Setup(
      String map, int partyLevel, int enemyLevel, List<String> units, boolean allSkills) {
    public Setup {
      units = units == null ? Collections.emptyList() : List.copyOf(units);
    }
  }

  private static final int DISTANCE = 5;

  /** Everything usable in battle is there to try out. */
  private static final int ITEMS_OF_EACH = 3;

  /** Maps with a battlefield: the enemies stand where the map's first group does. */
  public static List<GameMap> maps(GameContent content) {
    return content.maps().stream().filter(map -> !map.enemies().isEmpty()).toList();
  }

  public static Arena prepare(GameContent content, Setup setup, Dice dice) {
    GameMap map = content.map(setup.map());
    GridPos center = map.enemies().getFirst().pos();
    GameState state =
        new GameState(
            World.party(content, setup.partyLevel()), map.id(), partyPosition(map, center));
    if (setup.allSkills()) {
      state.getParty().forEach(member -> master(member, content));
    }
    // The map's own enemies would only stand in the way.
    map.enemies().forEach(group -> state.setSwitch(World.defeatedKey(group), true));
    content.items().stream()
        .filter(item -> item.kind() == ItemKind.CONSUMABLE || item.kind() == ItemKind.BATTLE)
        .forEach(item -> state.getInventory().add(item.id(), ITEMS_OF_EACH));
    EnemyGroup enemies =
        EnemyGroup.builder()
            .id("arena")
            .pos(center)
            .level(setup.enemyLevel())
            .units(setup.units())
            .build();
    return builder().world(new World(content, state, dice)).enemies(enemies).build();
  }

  public Battle startBattle() {
    return world.startBattle(enemies);
  }

  private static void master(PartyMember member, GameContent content) {
    if (content.ultimateSkill() != null) {
      member.learn(content.ultimateSkill());
    }
    member.master(content.skillsById());
  }

  /** A tile as far from the enemies as {@link #DISTANCE} allows. */
  private static GridPos partyPosition(GameMap map, GridPos center) {
    return Pathfinder.reachable(
            center,
            DISTANCE,
            pos -> map.walkable(pos) && map.npcs().stream().noneMatch(npc -> npc.pos().equals(pos)))
        .entrySet()
        .stream()
        .max(Map.Entry.comparingByValue())
        .orElseThrow()
        .getKey();
  }
}
