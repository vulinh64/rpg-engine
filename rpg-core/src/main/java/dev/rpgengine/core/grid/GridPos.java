package dev.rpgengine.core.grid;

import lombok.Builder;

@Builder
public record GridPos(int x, int y) {

  public static GridPos of(int x, int y) {
    return builder().x(x).y(y).build();
  }

  public GridPos step(Direction direction) {
    return of(x + direction.getDx(), y + direction.getDy());
  }

  /** Distance in four-way steps. */
  public int distanceTo(GridPos other) {
    return Math.abs(x - other.x) + Math.abs(y - other.y);
  }
}
