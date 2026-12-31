package dev.rpgengine.core.item;

import com.fasterxml.jackson.annotation.JsonAlias;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.ability.Levels;
import java.util.Collection;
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
    @JsonAlias("spirit") int intelligence,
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
    Map<Element, Integer> resistances,
    Map<String, Integer> statusResistances) {

  public static final Bonus NONE = builder().build();

  public Bonus {
    resistances = resistances == null ? Collections.emptyMap() : Map.copyOf(resistances);
    statusResistances =
        statusResistances == null ? Collections.emptyMap() : Map.copyOf(statusResistances);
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
        .critChance(critChance + other.critChance)
        .critBonus(critBonus + other.critBonus)
        .move(move + other.move)
        .regen(regen + other.regen)
        .resistances(sum(resistances, other.resistances))
        .statusResistances(sum(statusResistances, other.statusResistances))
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
      default -> NONE;
    };
  }
}
