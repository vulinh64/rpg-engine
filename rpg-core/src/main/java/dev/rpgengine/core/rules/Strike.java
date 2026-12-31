package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.item.Bonus;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * One blow of a basic attack.
 *
 * @param percent how much of the damage it does, after the target's defence
 * @param bonus what only counts for this blow, such as the attack of the weapon in this hand
 * @param onHit what this blow does on top
 */
@Builder
public record Strike(int percent, Bonus bonus, List<Ability> onHit) {

  /** The only blow of those who don't fight in a special way. */
  static final Strike PLAIN = builder().percent(100).build();

  public Strike {
    bonus = bonus == null ? Bonus.NONE : bonus;
    onHit = onHit == null ? Collections.emptyList() : List.copyOf(onHit);
  }
}
