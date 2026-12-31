package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.ability.Levels;
import dev.rpgengine.core.item.Bonus;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import lombok.Builder;

/**
 * A status effect. It can have several levels, for spells that make it stronger.
 *
 * @param turns how many of its own phases the effect lasts
 * @param mostTurns if set, the effect lasts a random number of turns up to this many; 0 for always
 *     the same
 * @param longerWithIntelligence whether it lasts longer the more intelligence its causer has
 * @param healthPercentPerTurn change of max health per turn; negative hurts, positive heals
 * @param endsOnHitPercent chance that taking a hit ends the effect
 * @param buff whether the effect is a good one
 * @param outlastsBattle whether it goes on after the battle. A buff then lasts ten tiles of walking
 *     for each turn, and heals with every tile. Anything else stays until it is cured, and costs a
 *     point of health with every tile if it costs health in battle.
 * @param missesUnlessBehind makes basic attacks from the front and the side miss
 * @param nullifies an element that does no damage meanwhile, or null
 * @param prevents ids of statuses that end and can't be caught meanwhile
 * @param abilities bonuses, which may be negative, and resistances for as long as it lasts
 * @param levels how many values the abilities can have
 */
@Builder(toBuilder = true)
public record StatusDefinition(
    String id,
    String name,
    int turns,
    int mostTurns,
    boolean longerWithIntelligence,
    int healthPercentPerTurn,
    int endsOnHitPercent,
    boolean buff,
    boolean outlastsBattle,
    boolean missesUnlessBehind,
    boolean preventsAction,
    boolean preventsMove,
    boolean preventsCasting,
    Element nullifies,
    Set<String> prevents,
    List<Ability> abilities,
    int levels) {

  public StatusDefinition {
    prevents = prevents == null ? Collections.emptySet() : Set.copyOf(prevents);
    abilities = abilities == null ? Collections.emptyList() : List.copyOf(abilities);
    levels = Math.max(1, levels);
  }

  /** What it adds at its first or only level. */
  public Bonus bonus() {
    return Bonus.of(abilities, 1);
  }

  /** The status as it is at one of its levels. */
  public StatusDefinition at(int level) {
    if (levels == 1) {
      return this;
    }
    return toBuilder()
        .abilities(abilities.stream().map(ability -> at(ability, level)).toList())
        .levels(1)
        .build();
  }

  private static Ability at(Ability ability, int level) {
    return switch (ability) {
      case Ability.Improve improve ->
          Ability.Improve.builder()
              .attribute(improve.attribute())
              .amount(List.of(Levels.at(improve.amount(), level)))
              .build();
      case Ability.Resist resist ->
          Ability.Resist.builder()
              .element(resist.element())
              .amount(List.of(Levels.at(resist.amount(), level)))
              .build();
      case Ability.ResistStatus resist ->
          Ability.ResistStatus.builder()
              .status(resist.status())
              .chance(List.of(Levels.at(resist.chance(), level)))
              .build();
      case Ability.Relieve relieve ->
          Ability.Relieve.builder()
              .status(relieve.status())
              .amount(List.of(Levels.at(relieve.amount(), level)))
              .build();
      case Ability.Shorten shorten ->
          Ability.Shorten.builder()
              .status(shorten.status())
              .turns(List.of(Levels.at(shorten.turns(), level)))
              .build();
      default -> ability;
    };
  }
}
