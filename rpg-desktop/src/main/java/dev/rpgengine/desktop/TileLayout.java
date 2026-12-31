package dev.rpgengine.desktop;

import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.desktop.TileSet.Style;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/** Picks the pictures for each place on a map by looking at what is around it. */
@RequiredArgsConstructor
final class TileLayout {

  /**
   * A tile, or one quarter of it.
   *
   * @param right -1 for the left half, 1 for the right half, 0 for the whole tile
   * @param down -1 for the upper half, 1 for the lower half, 0 for the whole tile
   */
  @Builder
  record Piece(int tile, int right, int down) {}

  private static final int BLEND_CENTER = 1;
  private static final int BLEND_CORNERS = 9;
  private static final int HOUSE_WALL = 6;
  private static final int HOUSE_DOOR = 9;
  private static final int HOUSE_WINDOW = 10;

  private final TileSet tileSet;
  private final GameMap map;

  /** What to draw at a place, from the bottom up. */
  List<Piece> at(int x, int y) {
    Style style = tileSet.style(map.id(), map.tileAt(GridPos.of(x, y)));
    List<Piece> pieces = new ArrayList<>();
    if (style.ground() != null) {
      pieces.add(whole(style.ground()));
    }
    switch (style.kind()) {
      case PLAIN -> pieces.add(whole(style.tiles().get(pick(x, y, style.tiles().size()))));
      case BLEND -> {
        for (int down = -1; down <= 1; down += 2) {
          for (int right = -1; right <= 1; right += 2) {
            int tile = style.tiles().get(blend(x, y, right, down));
            pieces.add(Piece.builder().tile(tile).right(right).down(down).build());
          }
        }
      }
      case HOUSE -> pieces.add(whole(style.tiles().get(house(x, y))));
      case WALL -> pieces.add(whole(style.tiles().get(same(x, y, 0, 1) ? 0 : 1)));
    }
    return pieces;
  }

  /** Each quarter only depends on its own three neighbours, so paths of any width work. */
  private int blend(int x, int y, int right, int down) {
    boolean beside = same(x, y, right, 0);
    boolean above = same(x, y, 0, down);
    if (beside && above && !same(x, y, right, down)) {
      if (down < 0) {
        return right < 0 ? BLEND_CORNERS : BLEND_CORNERS + 1;
      }
      return right < 0 ? BLEND_CORNERS + 3 : BLEND_CORNERS + 2;
    }
    int column = beside ? BLEND_CENTER : BLEND_CENTER + right;
    int row = above ? BLEND_CENTER : BLEND_CENTER + down;
    return row * 3 + column;
  }

  private int house(int x, int y) {
    boolean left = same(x, y, -1, 0);
    boolean right = same(x, y, 1, 0);
    int side = right ? 1 : 2;
    int column = left ? side : 0;
    if (same(x, y, 0, 1)) {
      return same(x, y, 0, -1) ? 3 + column : column;
    }
    if (column != 1) {
      return HOUSE_WALL + column;
    }
    return same(x, y, -2, 0) ? HOUSE_WINDOW : HOUSE_DOOR;
  }

  /** Whether the neighbour is the same terrain. Terrain goes on beyond the edge of the map. */
  private boolean same(int x, int y, int right, int down) {
    GridPos neighbour = GridPos.of(x + right, y + down);
    if (!map.contains(neighbour)) {
      return true;
    }
    char here = map.tileAt(GridPos.of(x, y));
    char there = map.tileAt(neighbour);
    return there == here || tileSet.style(map.id(), here).joins().indexOf(there) >= 0;
  }

  private static Piece whole(int tile) {
    return Piece.builder().tile(tile).build();
  }

  /** Looks random, but is the same every time a map is drawn. */
  private static int pick(int x, int y, int count) {
    return new SplittableRandom(((long) x << 32) | y).nextInt(count);
  }
}
