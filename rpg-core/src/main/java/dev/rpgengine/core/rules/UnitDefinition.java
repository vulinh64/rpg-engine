package dev.rpgengine.core.rules;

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
 */
@Builder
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
    int slayReward) {

  public UnitDefinition {
    resistances = resistances == null ? Collections.emptyMap() : Map.copyOf(resistances);
    statusResistances =
        statusResistances == null ? Collections.emptyMap() : Map.copyOf(statusResistances);
    skills = skills == null ? Collections.emptyList() : List.copyOf(skills);
  }
}
