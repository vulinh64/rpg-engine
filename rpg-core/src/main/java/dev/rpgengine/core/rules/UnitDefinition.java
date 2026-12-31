package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.item.Loot;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;

/**
 * Template for a hero or an enemy.
 *
 * @param critBonus extra damage of a critical hit, in percent
 * @param resistances element to flat damage reduction
 * @param statusResistances status id to chance of blocking it
 * @param skills the computer uses the most effective one, and of equals the first
 * @param onHit what basic attacks do besides their usual damage: damage or statuses
 * @param weaknesses elements that do half of their unreduced damage on top
 * @param blank whether there is no life in the unit: immune to {@link Element#LIFE}, and draining it
 *     gives nothing back
 * @param deathless whether it can't be killed at once, such as a boss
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
    Map<Element, Integer> resistances,
    Map<String, Integer> statusResistances,
    List<KnownSkill> skills,
    List<Ability> onHit,
    Set<Element> weaknesses,
    boolean blank,
    boolean deathless,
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
    weaknesses = weaknesses == null ? Collections.emptySet() : Set.copyOf(weaknesses);
    onHit = onHit == null ? Collections.emptyList() : List.copyOf(onHit);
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
