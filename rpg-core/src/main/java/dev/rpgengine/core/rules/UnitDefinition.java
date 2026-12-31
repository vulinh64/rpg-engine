package dev.rpgengine.core.rules;

import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.item.Loot;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * Template for a hero or an enemy.
 *
 * @param critBonus extra damage of a critical hit, in percent
 * @param resistances element to flat damage reduction
 * @param statusResistances status id to chance of blocking it
 * @param drainable whether draining this unit gives anything back
 * @param slayReward resource restored to every {@link ResourceSource#SLAYING} hero on its death
 * @param money what the party gets for defeating the unit
 * @param canSteal whether the unit can steal in battle
 * @param carries what can be stolen from the unit, or null
 * @param drops what the unit may leave behind when the battle is won
 */
@Builder(toBuilder = true)
public record UnitDefinition(
    String id,
    String name,
    Growth growth,
    ResourceSource resourceSource,
    int weaponPower,
    int armor,
    int attackRange,
    int accuracy,
    int evasion,
    int critChance,
    int critBonus,
    Map<String, Integer> resistances,
    Map<String, Integer> statusResistances,
    List<String> skills,
    boolean drainable,
    int experience,
    int slayReward,
    int money,
    boolean canSteal,
    Loot carries,
    List<Loot> drops) {

  public UnitDefinition {
    resistances = resistances == null ? Collections.emptyMap() : Map.copyOf(resistances);
    statusResistances =
        statusResistances == null ? Collections.emptyMap() : Map.copyOf(statusResistances);
    skills = skills == null ? Collections.emptyList() : List.copyOf(skills);
    drops = drops == null ? Collections.emptyList() : List.copyOf(drops);
  }

  /** The same unit with everything but its core stats improved; those are in {@link Stats}. */
  public UnitDefinition with(Bonus bonus) {
    return toBuilder()
        .weaponPower(weaponPower + bonus.attack())
        .armor(armor + bonus.armor())
        .accuracy(accuracy + bonus.accuracy())
        .evasion(evasion + bonus.evasion())
        .critChance(critChance + bonus.critChance())
        .critBonus(critBonus + bonus.critBonus())
        .resistances(Bonus.sum(resistances, bonus.resistances()))
        .statusResistances(Bonus.sum(statusResistances, bonus.statusResistances()))
        .build();
  }
}
