package dev.rpgengine.core.rules;

import lombok.Builder;

/**
 * A status effect.
 *
 * @param turns how many of its own phases the effect lasts
 * @param healthPercentPerTurn change of max health per turn; negative hurts, positive heals
 * @param accuracyModifier added to the bearer's hit chance
 * @param endsOnHitPercent chance that taking a hit ends the effect
 */
@Builder
public record StatusDefinition(
    String id,
    String name,
    int turns,
    int healthPercentPerTurn,
    int accuracyModifier,
    int endsOnHitPercent,
    boolean preventsAction,
    boolean preventsMove,
    boolean preventsCasting) {}
