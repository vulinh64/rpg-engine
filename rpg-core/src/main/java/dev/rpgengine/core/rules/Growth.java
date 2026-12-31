package dev.rpgengine.core.rules;

import lombok.Builder;

/**
 * How a unit's stats grow.
 *
 * @param health extra health on top of what vitality and strength give, or null for none
 */
@Builder(toBuilder = true)
public record Growth(
    StatCurve strength,
    StatCurve intelligence,
    StatCurve vitality,
    StatCurve speed,
    StatCurve health) {

  public Stats at(int level, int levelCap) {
    return Stats.builder()
        .strength(strength.valueAt(level, levelCap))
        .intelligence(intelligence.valueAt(level, levelCap))
        .vitality(vitality.valueAt(level, levelCap))
        .speed(speed.valueAt(level, levelCap))
        .healthBonus(health == null ? 0 : health.valueAt(level, levelCap))
        .build();
  }
}
