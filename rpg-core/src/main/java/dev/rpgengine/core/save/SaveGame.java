package dev.rpgengine.core.save;

import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.item.EquipmentSlot;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;

/**
 * Everything needed to continue a game, as it is written to disk. Units, items and maps are stored
 * by id, so a save picks up changes to the game data.
 *
 * @param version the format; raise {@link #FORMAT} when older saves can't be read any more
 * @param mods ids of the mods in use, which the save may need; empty in saves from before mods
 */
@Builder(toBuilder = true)
public record SaveGame(
    int version,
    String map,
    GridPos pos,
    Direction facing,
    List<Member> party,
    Set<String> switches,
    Map<String, Integer> variables,
    Map<String, Integer> items,
    int money,
    List<String> mods) {

  /**
   * @param boosts what permanent boosts have added up to
   * @param skills skill id to the level the hero has it at
   * @param skillPoints points not spent yet, or null in saves from before there were any
   * @param taught ids of the skills an event has taught the hero
   * @param effect id of the status an item has given the hero for a while, or null
   * @param effectSteps how many tiles it still lasts
   * @param ailments ids of the statuses the hero has until they are cured
   */
  @Builder
  public record Member(
      String unit,
      int level,
      int experience,
      int health,
      int resource,
      Map<EquipmentSlot, String> equipment,
      Bonus boosts,
      Map<String, Integer> skills,
      Integer skillPoints,
      Set<String> taught,
      String effect,
      int effectSteps,
      Set<String> ailments) {
    public Member {
      equipment = equipment == null ? Collections.emptyMap() : Map.copyOf(equipment);
      boosts = boosts == null ? Bonus.NONE : boosts;
      skills = skills == null ? Collections.emptyMap() : Map.copyOf(skills);
      taught = taught == null ? Collections.emptySet() : Set.copyOf(taught);
      ailments = ailments == null ? Collections.emptySet() : Set.copyOf(ailments);
    }
  }

  public static final int FORMAT = 1;

  public SaveGame {
    party = party == null ? Collections.emptyList() : List.copyOf(party);
    switches = switches == null ? Collections.emptySet() : Set.copyOf(switches);
    variables = variables == null ? Collections.emptyMap() : Map.copyOf(variables);
    items = items == null ? Collections.emptyMap() : Map.copyOf(items);
    mods = mods == null ? Collections.emptyList() : List.copyOf(mods);
  }
}
