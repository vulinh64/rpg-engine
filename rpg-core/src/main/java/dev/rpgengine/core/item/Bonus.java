package dev.rpgengine.core.item;

import java.util.Collections;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What equipment and permanent boosts add to a hero. Bonuses always add up.
 *
 * @param health added to the maximum
 * @param resource added to the maximum
 * @param regen health gained at the start of each of the hero's turns in battle
 * @param resistances element to flat damage reduction
 * @param statusResistances status id to chance of blocking it
 */
@Builder
public record Bonus(
    int strength,
    int spirit,
    int vitality,
    int speed,
    int health,
    int resource,
    int attack,
    int armor,
    int accuracy,
    int evasion,
    int critChance,
    int critBonus,
    int move,
    int regen,
    Map<String, Integer> resistances,
    Map<String, Integer> statusResistances) {

  public static final Bonus NONE = builder().build();

  public Bonus {
    resistances = resistances == null ? Collections.emptyMap() : Map.copyOf(resistances);
    statusResistances =
        statusResistances == null ? Collections.emptyMap() : Map.copyOf(statusResistances);
  }

  public static Map<String, Integer> sum(Map<String, Integer> one, Map<String, Integer> other) {
    return Stream.of(one, other)
        .flatMap(map -> map.entrySet().stream())
        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, Integer::sum));
  }

  public Bonus plus(Bonus other) {
    return builder()
        .strength(strength + other.strength)
        .spirit(spirit + other.spirit)
        .vitality(vitality + other.vitality)
        .speed(speed + other.speed)
        .health(health + other.health)
        .resource(resource + other.resource)
        .attack(attack + other.attack)
        .armor(armor + other.armor)
        .accuracy(accuracy + other.accuracy)
        .evasion(evasion + other.evasion)
        .critChance(critChance + other.critChance)
        .critBonus(critBonus + other.critBonus)
        .move(move + other.move)
        .regen(regen + other.regen)
        .resistances(sum(resistances, other.resistances))
        .statusResistances(sum(statusResistances, other.statusResistances))
        .build();
  }
}
