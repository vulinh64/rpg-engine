package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.GridPos;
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
 */
@Builder
public record EnemyGroup(
    String id,
    GridPos pos,
    int aggroRadius,
    int level,
    List<String> units,
    boolean inescapable,
    boolean once) {

  public EnemyGroup {
    units = units == null ? Collections.emptyList() : List.copyOf(units);
  }
}
