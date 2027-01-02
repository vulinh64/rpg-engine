package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Terrain;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * A map drawn as text, one character per tile.
 *
 * @param theme which set of pictures the client draws it with
 * @param solid the characters that block movement
 * @param counters the solid characters the party can talk across
 * @param landmark where it is on the map of the world, or null if it isn't there
 * @param within id of the map whose landmark counts for this one too, such as the town a house is
 *     in; null for none
 */
@Builder(toBuilder = true)
public record GameMap(
    String id,
    String name,
    String theme,
    List<String> rows,
    String solid,
    String counters,
    List<Npc> npcs,
    List<Exit> exits,
    List<EnemyGroup> enemies,
    Landmark landmark,
    String within)
    implements Terrain {

  public GameMap {
    rows = rows == null ? Collections.emptyList() : List.copyOf(rows);
    solid = solid == null ? "" : solid;
    counters = counters == null ? "" : counters;
    npcs = npcs == null ? Collections.emptyList() : List.copyOf(npcs);
    exits = exits == null ? Collections.emptyList() : List.copyOf(exits);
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

  public boolean isCounter(GridPos pos) {
    return contains(pos) && counters.indexOf(tileAt(pos)) >= 0;
  }

  @Override
  public boolean walkable(GridPos pos) {
    return contains(pos) && solid.indexOf(tileAt(pos)) < 0;
  }
}
