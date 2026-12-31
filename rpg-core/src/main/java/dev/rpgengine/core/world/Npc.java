package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.GridPos;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * A character on a map.
 *
 * @param pages the last page whose condition holds is the one that runs
 */
@Builder
public record Npc(String id, String name, GridPos pos, List<ScriptPage> pages) {

  public Npc {
    pages = pages == null ? Collections.emptyList() : List.copyOf(pages);
  }
}
