package dev.rpgengine.core.item;

import com.fasterxml.jackson.annotation.JsonAlias;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.ability.Levels;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What equipment, passive skills and permanent boosts add to a hero. Bonuses always add up.
 *
 * @param elusion taken off the chance of attacks from the front and the side
 * @param health added to the maximum
 * @param resource added to the maximum
 * @param regen health gained at the start of each of the hero's turns in battle, and while walking
 * @param regenExtra up to this much more with each regeneration, at random
 * @param spellDamage percent added to the damage of spells
 * @param spellSaving percent taken off the cost of spells
 * @param block percent chance to stop a basic attack from the front or the side
 * @param penetration taken off the target's defence, in percent of the attacker's strength
 * @param steadyAim percent of the attacks that would miss which don't
 * @param resistances element to flat damage reduction
 * @param statusResistances status id to chance of blocking it
 * @param statusRelief status id to health it costs less each turn
 * @param statusTurns status id to turns it lasts less
 * @param weaknesses elements that do extra damage
 */
@Builder(toBuilder = true)
public record Bonus(
    int strength,
    @JsonAlias("spirit") int intelligence,
    int vitality,
    int speed,
    int health,
    int resource,
    int attack,
    int armor,
    int accuracy,
    int evasion,
    int elusion,
    int critChance,
    int critBonus,
    int move,
    int regen,
    int regenExtra,
    int spellDamage,
    int spellSaving,
    int block,
    int penetration,
    int steadyAim,
    Map<Element, Integer> resistances,
    Map<String, Integer> statusResistances,
    Map<String, Integer> statusRelief,
    Map<String, Integer> statusTurns,
    Set<Element> weaknesses) {

  public static final Bonus NONE = builder().build();

  public Bonus {
    resistances = resistances == null ? Collections.emptyMap() : Map.copyOf(resistances);
    statusResistances =
        statusResistances == null ? Collections.emptyMap() : Map.copyOf(statusResistances);
    statusRelief = statusRelief == null ? Collections.emptyMap() : Map.copyOf(statusRelief);
    statusTurns = statusTurns == null ? Collections.emptyMap() : Map.copyOf(statusTurns);
    weaknesses = weaknesses == null ? Collections.emptySet() : Set.copyOf(weaknesses);
  }

  /** What the bonuses and resistances among the abilities add up to. */
  public static Bonus of(Collection<Ability> abilities, int level) {
    return abilities.stream().map(ability -> of(ability, level)).reduce(NONE, Bonus::plus);
  }

  public static <K> Map<K, Integer> sum(Map<K, Integer> one, Map<K, Integer> other) {
    return Stream.of(one, other)
        .flatMap(map -> map.entrySet().stream())
        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, Integer::sum));
  }

  public static <E> Set<E> union(Set<E> one, Set<E> other) {
    return Stream.concat(one.stream(), other.stream()).collect(Collectors.toUnmodifiableSet());
  }

  public Bonus plus(Bonus other) {
    return builder()
        .strength(strength + other.strength)
        .intelligence(intelligence + other.intelligence)
        .vitality(vitality + other.vitality)
        .speed(speed + other.speed)
        .health(health + other.health)
        .resource(resource + other.resource)
        .attack(attack + other.attack)
        .armor(armor + other.armor)
        .accuracy(accuracy + other.accuracy)
        .evasion(evasion + other.evasion)
        .elusion(elusion + other.elusion)
        .critChance(critChance + other.critChance)
        .critBonus(critBonus + other.critBonus)
        .move(move + other.move)
        .regen(regen + other.regen)
        .regenExtra(regenExtra + other.regenExtra)
        .spellDamage(spellDamage + other.spellDamage)
        .spellSaving(spellSaving + other.spellSaving)
        .block(block + other.block)
        .penetration(penetration + other.penetration)
        .steadyAim(steadyAim + other.steadyAim)
        .resistances(sum(resistances, other.resistances))
        .statusResistances(sum(statusResistances, other.statusResistances))
        .statusRelief(sum(statusRelief, other.statusRelief))
        .statusTurns(sum(statusTurns, other.statusTurns))
        .weaknesses(union(weaknesses, other.weaknesses))
        .build();
  }

  /** The part that only matters for the blows of the weapon it comes from. */
  public Bonus ofBlows() {
    return builder()
        .attack(attack)
        .accuracy(accuracy)
        .critChance(critChance)
        .critBonus(critBonus)
        .penetration(penetration)
        .steadyAim(steadyAim)
        .build();
  }

  /** Everything but {@link #ofBlows}. */
  public Bonus besidesBlows() {
    return toBuilder()
        .attack(0)
        .accuracy(0)
        .critChance(0)
        .critBonus(0)
        .penetration(0)
        .steadyAim(0)
        .build();
  }

  private static Bonus of(Ability ability, int level) {
    return switch (ability) {
      case Ability.Improve improve ->
          improve.attribute().of(Levels.at(improve.amount(), level));
      case Ability.Resist resist ->
          builder()
              .resistances(Map.of(resist.element(), Levels.at(resist.amount(), level)))
              .build();
      case Ability.ResistStatus resist ->
          builder()
              .statusResistances(Map.of(resist.status(), Levels.at(resist.chance(), level)))
              .build();
      case Ability.Relieve relieve ->
          builder()
              .statusRelief(Map.of(relieve.status(), Levels.at(relieve.amount(), level)))
              .build();
      case Ability.Shorten shorten ->
          builder()
              .statusTurns(Map.of(shorten.status(), Levels.at(shorten.turns(), level)))
              .build();
      case Ability.Expose expose -> builder().weaknesses(Set.of(expose.element())).build();
      default -> NONE;
    };
  }
}
