package dev.rpgengine.core.battle;

import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;

/** Where an attacker stands relative to the way its target is facing. */
public enum AttackAngle {
  FRONT,
  SIDE,
  BACK;

  /** Exact diagonals count as front or back, never as side. */
  public static AttackAngle of(GridPos attacker, GridPos target, Direction targetFacing) {
    int dx = attacker.x() - target.x();
    int dy = attacker.y() - target.y();
    int forward = dx * targetFacing.getDx() + dy * targetFacing.getDy();
    int sideways = Math.abs(dx * targetFacing.getDy() - dy * targetFacing.getDx());
    if (Math.abs(forward) < sideways) {
      return SIDE;
    }
    return forward < 0 ? BACK : FRONT;
  }
}
