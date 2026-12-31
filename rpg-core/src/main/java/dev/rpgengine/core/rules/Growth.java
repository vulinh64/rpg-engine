package dev.rpgengine.core.rules;

import lombok.Builder;

@Builder(toBuilder = true)
public record Growth(
    StatCurve strength, StatCurve intelligence, StatCurve vitality, StatCurve speed) {

  public Stats at(int level, int levelCap) {
    return Stats.builder()
        .strength(strength.valueAt(level, levelCap))
        .intelligence(intelligence.valueAt(level, levelCap))
        .vitality(vitality.valueAt(level, levelCap))
        .speed(speed.valueAt(level, levelCap))
        .build();
  }
}
