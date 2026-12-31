package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import lombok.Builder;

/**
 * A tile that leads to another place as soon as the party stands on it, such as a door or a gate.
 *
 * @param map id of the map it leads to
 * @param to where the party arrives there
 * @param facing where the party looks on arrival, or null to keep looking the same way
 */
@Builder
public record Exit(GridPos pos, String map, GridPos to, Direction facing) {}
