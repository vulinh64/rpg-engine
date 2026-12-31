package dev.rpgengine.core.rules;

import java.util.Collections;
import java.util.Map;
import lombok.Builder;

/**
 * A skill. Skills never miss; flat resistances and status resistances still apply.
 *
 * @param range distance from the caster to the aimed tile
 * @param radius how far the effect spreads around the aimed tile; 0 hits one tile
 * @param damage base damage per element
 * @param drainPercent share of the damage returned to the caster's resource, from drainable targets
 * @param statuses status id to chance of applying it
 */
@Builder
public record SkillDefinition(
    String id,
    String name,
    SkillTarget target,
    int cost,
    int range,
    int radius,
    Map<String, Integer> damage,
    int heal,
    int drainPercent,
    Map<String, Integer> statuses) {

  public SkillDefinition {
    damage = damage == null ? Collections.emptyMap() : Map.copyOf(damage);
    statuses = statuses == null ? Collections.emptyMap() : Map.copyOf(statuses);
  }
}
