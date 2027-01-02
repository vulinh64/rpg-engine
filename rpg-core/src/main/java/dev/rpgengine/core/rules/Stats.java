package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Attribute;
import dev.rpgengine.core.item.Bonus;
import java.util.Collections;
import java.util.Map;
import lombok.Builder;

/**
 * Core stats at one level, and the values derived from them. All balance constants live here.
 *
 * @param healthBonus added to the maximum
 * @param resourceBonus added to the maximum
 * @param elusion taken off the chance of attacks from the front and the side
 * @param regen health gained each turn, and while walking
 * @param regenExtra up to this much more each time, at random
 * @param spellDamage percent added to the damage of spells
 * @param spellSaving percent taken off the cost of spells
 * @param statusRelief status id to health it costs less each turn
 * @param statusTurns status id to turns it lasts less
 */
@Builder(toBuilder = true)
public record Stats(
    int strength,
    int intelligence,
    int vitality,
    int speed,
    int healthBonus,
    int resourceBonus,
    int moveBonus,
    int elusion,
    int regen,
    int regenExtra,
    int spellDamage,
    int spellSaving,
    Map<String, Integer> statusRelief,
    Map<String, Integer> statusTurns) {

  /** Nobody has more health, however strong. Hard fights come from more opponents instead. */
  public static final int MAX_HEALTH = 1000;

  private static final int MAX_MOVE = 8;

  public Stats {
    statusRelief = statusRelief == null ? Collections.emptyMap() : Map.copyOf(statusRelief);
    statusTurns = statusTurns == null ? Collections.emptyMap() : Map.copyOf(statusTurns);
  }

  /** What a unit of this level is worth in experience: 10% more with each level. */
  public static int reward(int base, int level) {
    return base * (9 + level) / 10;
  }

  /** What it is worth in money. That grows with the square of the level, as prices do. */
  public static int money(int base, int level) {
    return base * (9 + level * level) / 10;
  }

  public int maxHealth() {
    return Math.min(MAX_HEALTH, 10 + vitality * 8 + strength * 3 + healthBonus);
  }

  public int maxResource() {
    return 5 + intelligence * 8 + vitality * 2 + resourceBonus;
  }

  /**
   * Added to the damage of every element of a spell, and to what it heals.
   *
   * @param scaling see {@link SkillDefinition}
   */
  public int spellPower(Map<Attribute, Integer> scaling) {
    if (scaling.isEmpty()) {
      return intelligence;
    }
    return scaling.entrySet().stream()
            .mapToInt(entry -> points(entry.getKey()) * entry.getValue())
            .sum()
        / 100;
  }

  /** How much longer than usual the ailments last that the unit causes. */
  public int ailmentTurns() {
    return intelligence / 10;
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
        .elusion(elusion + bonus.elusion())
        .regen(regen + bonus.regen())
        .regenExtra(regenExtra + bonus.regenExtra())
        .spellDamage(spellDamage + bonus.spellDamage())
        .spellSaving(spellSaving + bonus.spellSaving())
        .statusRelief(Bonus.sum(statusRelief, bonus.statusRelief()))
        .statusTurns(Bonus.sum(statusTurns, bonus.statusTurns()))
        .build();
  }

  private int points(Attribute attribute) {
    return switch (attribute) {
      case STRENGTH -> strength;
      case INTELLIGENCE -> intelligence;
      case VITALITY -> vitality;
      case SPEED -> speed;
      default -> throw new IllegalArgumentException("Nothing scales with " + attribute);
    };
  }
}
