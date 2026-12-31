package dev.rpgengine.core.grid;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Four-way facing. Y grows downwards, matching the row order of text maps. */
@Getter
@RequiredArgsConstructor
public enum Direction {
  UP(0, -1),
  RIGHT(1, 0),
  DOWN(0, 1),
  LEFT(-1, 0);

  private final int dx;
  private final int dy;

  /** The facing that best points from one tile to another; the horizontal axis wins ties. */
  public static Direction towards(GridPos from, GridPos to) {
    int dx = to.x() - from.x();
    int dy = to.y() - from.y();
    if (Math.abs(dx) >= Math.abs(dy)) {
      return dx >= 0 ? RIGHT : LEFT;
    }
    return dy > 0 ? DOWN : UP;
  }

  public Direction clockwise() {
    return values()[(ordinal() + 1) % values().length];
  }
}
