package dev.rpgengine.core.rules;

import lombok.Builder;

@Builder
public record Growth(StatCurve strength, StatCurve spirit, StatCurve vitality, StatCurve speed) {

  public Stats at(int level, int levelCap) {
    return Stats.builder()
        .strength(strength.valueAt(level, levelCap))
        .spirit(spirit.valueAt(level, levelCap))
        .vitality(vitality.valueAt(level, levelCap))
        .speed(speed.valueAt(level, levelCap))
        .build();
  }
}
