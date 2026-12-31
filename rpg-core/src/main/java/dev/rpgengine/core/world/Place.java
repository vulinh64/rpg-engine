package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.GridPos;
import lombok.Builder;

/** A tile on one of the maps. */
@Builder
public record Place(String map, GridPos pos) {}
