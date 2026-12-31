package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.Loot;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * Template for a hero or an enemy.
 *
 * @param critBonus extra damage of a critical hit, in percent of the attack before any defence
 * @param block percent chance to stop a basic attack from the front or the side
 * @param penetration taken off the target's defence, in percent of the unit's strength
 * @param steadyAim percent of the attacks that would miss which don't
 * @param strikes the blows of a basic attack; empty for a single plain one
 * @param resistances element to flat damage reduction
 * @param statusResistances status id to chance of blocking it
 * @param skills the computer uses the most effective one, and of equals the first
 * @param onHit what basic attacks do besides their usual damage: damage or statuses
 * @param weaknesses elements that do half of their unreduced damage on top, besides those that come
 *     with the properties
 * @param properties what kind of being it is
 * @param regenPercent share of its maximum health the unit regains each turn
 * @param tramplePercent share of its attack that the target's neighbours take when it attacks;
 *     nothing reduces or prevents that
 * @param deathless whether it can't be killed at once, such as a boss
 * @param slayReward resource restored to every {@link ResourceSource#SLAYING} hero on its death
 * @param money what the party gets for defeating the unit
 * @param canSteal whether the unit can steal in battle
 * @param equipment ids of the items a hero wears when the game starts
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
    int block,
    int penetration,
    int steadyAim,
    List<Strike> strikes,
    Map<Element, Integer> resistances,
    Map<String, Integer> statusResistances,
    List<KnownSkill> skills,
    List<Ability> onHit,
    Set<Element> weaknesses,
    Set<Property> properties,
    int regenPercent,
    int tramplePercent,
    boolean deathless,
    int experience,
    int slayReward,
    int money,
    boolean canSteal,
    Map<EquipmentSlot, String> equipment,
    Loot carries,
    List<Loot> drops) {

  public UnitDefinition {
    resistances = resistances == null ? Collections.emptyMap() : Map.copyOf(resistances);
    statusResistances =
        statusResistances == null ? Collections.emptyMap() : Map.copyOf(statusResistances);
    skills = skills == null ? Collections.emptyList() : List.copyOf(skills);
    weaknesses = weaknesses == null ? Collections.emptySet() : Set.copyOf(weaknesses);
    properties = properties == null ? Collections.emptySet() : Set.copyOf(properties);
    onHit = onHit == null ? Collections.emptyList() : List.copyOf(onHit);
    strikes = strikes == null ? Collections.emptyList() : List.copyOf(strikes);
    equipment = equipment == null ? Collections.emptyMap() : Map.copyOf(equipment);
    drops = drops == null ? Collections.emptyList() : List.copyOf(drops);
  }

  public boolean is(Property property) {
    return properties.contains(property);
  }

  /** The blows of a basic attack, at least one. */
  public List<Strike> blows() {
    return strikes.isEmpty() ? List.of(Strike.PLAIN) : strikes;
  }

  /** The unit as it is for one of its blows. */
  public UnitDefinition during(Strike blow) {
    return with(blow.bonus()).toBuilder()
        .onHit(Stream.concat(onHit.stream(), blow.onHit().stream()).toList())
        .build();
  }

  /** The unit with only the skills it has at a level. */
  public UnitDefinition atLevel(int level) {
    return toBuilder()
        .skills(skills.stream().filter(known -> known.fromLevel() <= level).toList())
        .build();
  }

  /** Whether the element does extra damage. Any weakness counts as one to {@link Element#OMNI}. */
  public boolean weakTo(Element element) {
    return Stream.concat(
            weaknesses.stream(),
            properties.stream().map(Property::getWeakness).filter(Objects::nonNull))
        .anyMatch(weakness -> element == Element.OMNI || weakness == element);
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
        .block(block + bonus.block())
        .penetration(penetration + bonus.penetration())
        .steadyAim(steadyAim + bonus.steadyAim())
        .resistances(Bonus.sum(resistances, bonus.resistances()))
        .statusResistances(Bonus.sum(statusResistances, bonus.statusResistances()))
        .weaknesses(Bonus.union(weaknesses, bonus.weaknesses()))
        .build();
  }
}
