package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.UnitDefinition;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * Enemies shown on the map as one figure, which the party fights on their own.
 *
 * @param aggroRadius walking distance at which the group attacks
 * @param inescapable whether the party has to fight to the end
 * @param once whether it stays away for good once beaten, such as a boss; others return when the
 *     party comes back to the map
 * @param exhibition a fight for show: there is nothing to steal or to find, the game goes on after
 *     a defeat, and the map's characters leave until it is over
 * @param extraPercent added to the experience and the money a victory brings
 */
@Builder
public record EnemyGroup(
    String id,
    GridPos pos,
    int aggroRadius,
    int level,
    List<String> units,
    boolean inescapable,
    boolean once,
    boolean exhibition,
    int extraPercent) {

  public EnemyGroup {
    units = units == null ? Collections.emptyList() : List.copyOf(units);
  }

  /** The experience for beating these units at the group's level. */
  int experience(List<UnitDefinition> defeated) {
    return withExtra(
        defeated.stream().mapToInt(unit -> Stats.reward(unit.experience(), level)).sum());
  }

  int money(List<UnitDefinition> defeated) {
    return withExtra(defeated.stream().mapToInt(unit -> Stats.money(unit.money(), level)).sum());
  }

  private int withExtra(int amount) {
    return amount + amount * extraPercent / 100;
  }
}
