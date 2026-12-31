package dev.rpgengine.core.rules;

import dev.rpgengine.core.item.Bonus;
import lombok.Builder;

/**
 * Core stats at one level, and the values derived from them. All balance constants live here.
 *
 * @param healthBonus added to the maximum
 * @param resourceBonus added to the maximum
 * @param regen health gained each turn
 */
@Builder
public record Stats(
    int strength,
    int spirit,
    int vitality,
    int speed,
    int healthBonus,
    int resourceBonus,
    int moveBonus,
    int regen) {

  private static final int MAX_MOVE = 8;

  public int maxHealth() {
    return 10 + vitality * 8 + strength * 3 + healthBonus;
  }

  public int maxResource() {
    return 5 + spirit * 8 + vitality * 2 + resourceBonus;
  }

  public int attack() {
    return strength * 3;
  }

  public int defence() {
    return speed + vitality / 2;
  }

  public int move() {
    return Math.min(MAX_MOVE, 3 + speed / 8 + moveBonus);
  }

  public Stats with(Bonus bonus) {
    return builder()
        .strength(strength + bonus.strength())
        .spirit(spirit + bonus.spirit())
        .vitality(vitality + bonus.vitality())
        .speed(speed + bonus.speed())
        .healthBonus(healthBonus + bonus.health())
        .resourceBonus(resourceBonus + bonus.resource())
        .moveBonus(moveBonus + bonus.move())
        .regen(regen + bonus.regen())
        .build();
  }
}
