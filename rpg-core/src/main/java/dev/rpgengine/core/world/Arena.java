package dev.rpgengine.core.world;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Pathfinder;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.Dice;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/** A single battle with freely chosen sides, separate from any game in progress. */
@Builder
public record Arena(World world, EnemyGroup enemies) {

  /**
   * What to fight, and where.
   *
   * @param gear left out, beginners have their starting gear and others that of their level
   */
  @Builder
  public record Setup(
      String map,
      int partyLevel,
      int enemyLevel,
      List<String> units,
      Training training,
      Gear gear) {
    public Setup {
      units = units == null ? Collections.emptyList() : List.copyOf(units);
      training = training == null ? Training.BEGINNER : training;
      if (gear == null) {
        gear = training == Training.BEGINNER ? Gear.STARTING : Gear.BOTH_HANDS;
      }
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
            party(content, setup.partyLevel(), setup.training(), setup.gear()),
            map.id(),
            partyPosition(map, center));
    content.items().stream()
        .filter(item -> item.kind() == ItemKind.CONSUMABLE || item.kind() == ItemKind.BATTLE)
        .forEach(item -> state.getInventory().add(item.id(), ITEMS_OF_EACH));
    // The map's own enemies would only stand in the way.
    map.enemies().forEach(group -> World.remove(group, state));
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

  /** The heroes at a level, trained and equipped, in full health. */
  static List<PartyMember> party(GameContent content, int level, Training training, Gear gear) {
    List<PartyMember> party = World.party(content, level);
    party.forEach(member -> train(member, training, content));
    party.forEach(member -> arm(member, gear, content));
    return party;
  }

  private static void train(PartyMember member, Training training, GameContent content) {
    switch (training) {
      case BEGINNER -> {
        // Nothing to add.
      }
      case POINTS_SPENT -> new PartySkills(content).spendAll(member);
      case MASTER -> {
        if (content.ultimateSkill() != null) {
          member.learn(content.ultimateSkill());
        }
        member.master(content.skillsById());
      }
    }
  }

  private static void arm(PartyMember member, Gear gear, GameContent content) {
    switch (gear) {
      case STARTING -> {
        // The party comes with it.
      }
      case BOTH_HANDS -> {
        equip(member, EquipmentSlot.WEAPON, content);
        equip(member, EquipmentSlot.OFF_HAND, content);
      }
      case ONE_WEAPON -> {
        equip(member, EquipmentSlot.WEAPON, content);
        member.unequip(EquipmentSlot.OFF_HAND);
      }
      case EVERYTHING ->
          List.of(EquipmentSlot.values()).forEach(slot -> equip(member, slot, content));
    }
    member.rest();
  }

  /** Gives the hero the latest there is for this place. */
  private static void equip(PartyMember member, EquipmentSlot slot, GameContent content) {
    content.items().stream()
        .filter(item -> item.level() > 0 && member.canWear(item, slot))
        .max(Comparator.comparingInt(ItemDefinition::level))
        .ifPresent(item -> member.equip(item, slot));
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
