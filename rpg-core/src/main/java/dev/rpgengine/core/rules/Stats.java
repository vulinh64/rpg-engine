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
    int intelligence,
    int vitality,
    int speed,
    int healthBonus,
    int resourceBonus,
    int moveBonus,
    int regen) {

  private static final int MAX_MOVE = 8;

  /** What a unit of this level is worth, in experience or money: 10% more with each level. */
  public static int reward(int base, int level) {
    return base * (9 + level) / 10;
  }

  public int maxHealth() {
    return 10 + vitality * 8 + strength * 3 + healthBonus;
  }

  public int maxResource() {
    return 5 + intelligence * 8 + vitality * 2 + resourceBonus;
  }

  /** Added to the damage of every element of a spell, and to what it heals. */
  public int spellPower() {
    return intelligence;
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

  /** Core stats don't drop below zero, whatever weakens them. */
  public Stats with(Bonus bonus) {
    return builder()
        .strength(Math.max(0, strength + bonus.strength()))
        .intelligence(Math.max(0, intelligence + bonus.intelligence()))
        .vitality(Math.max(0, vitality + bonus.vitality()))
        .speed(Math.max(0, speed + bonus.speed()))
        .healthBonus(healthBonus + bonus.health())
        .resourceBonus(resourceBonus + bonus.resource())
        .moveBonus(moveBonus + bonus.move())
        .regen(regen + bonus.regen())
        .build();
  }
}
