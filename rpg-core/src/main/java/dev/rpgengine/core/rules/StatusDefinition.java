package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.item.Bonus;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import lombok.Builder;

/**
 * A status effect.
 *
 * @param turns how many of its own phases the effect lasts
 * @param healthPercentPerTurn change of max health per turn; negative hurts, positive heals
 * @param endsOnHitPercent chance that taking a hit ends the effect
 * @param buff whether the effect is a good one
 * @param missesUnlessBehind makes basic attacks from the front and the side miss
 * @param nullifies an element that does no damage meanwhile, or null
 * @param prevents ids of statuses that end and can't be caught meanwhile
 * @param abilities bonuses, which may be negative, and resistances for as long as it lasts
 */
@Builder(toBuilder = true)
public record StatusDefinition(
    String id,
    String name,
    int turns,
    int healthPercentPerTurn,
    int endsOnHitPercent,
    boolean buff,
    boolean missesUnlessBehind,
    boolean preventsAction,
    boolean preventsMove,
    boolean preventsCasting,
    Element nullifies,
    Set<String> prevents,
    List<Ability> abilities) {

  public StatusDefinition {
    prevents = prevents == null ? Collections.emptySet() : Set.copyOf(prevents);
    abilities = abilities == null ? Collections.emptyList() : List.copyOf(abilities);
  }

  public Bonus bonus() {
    return Bonus.of(abilities, 1);
  }
}
