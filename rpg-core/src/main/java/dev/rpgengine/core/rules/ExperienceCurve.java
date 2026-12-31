package dev.rpgengine.core.rules;

import lombok.Builder;

/** Experience needed for the next level: {@code base + step * level}. */
@Builder
public record ExperienceCurve(int base, int step) {

  public int toNext(int level) {
    return base + step * level;
  }
}
