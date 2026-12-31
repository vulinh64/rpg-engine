package dev.rpgengine.core.rules;

import lombok.Builder;

/**
 * Growth of one stat: exactly {@code start} at level 1 and {@code target} at the level cap.
 *
 * @param curve 100 grows evenly, lower grows late, higher grows early. Use 0..200 to keep growth
 *     from overshooting the target
 */
@Builder(toBuilder = true)
public record StatCurve(int start, int target, int curve) {

  public int valueAt(int level, int levelCap) {
    if (levelCap <= 1) {
      return start;
    }
    long done = Math.clamp(level, 1, levelCap) - 1L;
    long span = levelCap - 1L;
    long weight = done * (done * (100 - curve) + curve * span);
    return (int) (start + (target - start) * weight / (span * span * 100));
  }
}
