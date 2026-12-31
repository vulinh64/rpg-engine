package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.GridPos;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * Enemies shown on the map as one figure.
 *
 * @param aggroRadius walking distance at which the group attacks; groups within the same distance
 *     of it join the fight
 */
@Builder
public record EnemyGroup(String id, GridPos pos, int aggroRadius, int level, List<String> units) {

  public EnemyGroup {
    units = units == null ? Collections.emptyList() : List.copyOf(units);
  }

  /** The groups that fight alongside this one, itself included. */
  List<EnemyGroup> joinedBy(List<EnemyGroup> groups) {
    return groups.stream().filter(other -> other.pos.distanceTo(pos) <= aggroRadius).toList();
  }
}
