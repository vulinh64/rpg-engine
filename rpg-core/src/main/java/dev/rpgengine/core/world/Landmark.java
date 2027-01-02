package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.GridPos;
import lombok.Builder;

/**
 * Where a map is on the map of the world, and as what it is shown there.
 *
 * @param pos the tile on the map of the world
 */
@Builder
public record Landmark(GridPos pos, Kind kind) {

  /** What a place is, for its symbol. */
  public enum Kind {
    TOWN,
    DUNGEON,
    /** Fields, woods and roads. */
    OUTDOORS
  }
}
