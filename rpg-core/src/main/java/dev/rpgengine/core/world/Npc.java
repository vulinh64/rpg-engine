package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.GridPos;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * A character on a map.
 *
 * @param life how much the party can drain before the character dies; 0 means it can't be drained
 * @param pages the last page whose condition holds is the one that runs
 */
@Builder
public record Npc(String id, String name, GridPos pos, int life, List<ScriptPage> pages) {

  public Npc {
    pages = pages == null ? Collections.emptyList() : List.copyOf(pages);
  }
}
