package dev.rpgengine.core.rules;

import lombok.Builder;

/** Core stats at one level, and the values derived from them. All balance constants live here. */
@Builder
public record Stats(int strength, int spirit, int vitality, int speed) {

  private static final int MAX_MOVE = 8;

  public int maxHealth() {
    return 10 + vitality * 8 + strength * 3;
  }

  public int maxResource() {
    return 5 + spirit * 8 + vitality * 2;
  }

  public int attack() {
    return strength * 3;
  }

  public int defence() {
    return speed + vitality / 2;
  }

  public int move() {
    return Math.min(MAX_MOVE, 2 + speed / 5);
  }
}
