package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Terrain;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * A map drawn as text, one character per tile.
 *
 * @param solid the characters that block movement
 */
@Builder
public record GameMap(
    String id,
    String name,
    List<String> rows,
    String solid,
    List<Npc> npcs,
    List<EnemyGroup> enemies)
    implements Terrain {

  public GameMap {
    rows = rows == null ? Collections.emptyList() : List.copyOf(rows);
    solid = solid == null ? "" : solid;
    npcs = npcs == null ? Collections.emptyList() : List.copyOf(npcs);
    enemies = enemies == null ? Collections.emptyList() : List.copyOf(enemies);
  }

  public int width() {
    return rows.isEmpty() ? 0 : rows.getFirst().length();
  }

  public int height() {
    return rows.size();
  }

  public boolean contains(GridPos pos) {
    return pos.x() >= 0 && pos.y() >= 0 && pos.x() < width() && pos.y() < height();
  }

  public char tileAt(GridPos pos) {
    return rows.get(pos.y()).charAt(pos.x());
  }

  @Override
  public boolean walkable(GridPos pos) {
    return contains(pos) && solid.indexOf(tileAt(pos)) < 0;
  }
}
