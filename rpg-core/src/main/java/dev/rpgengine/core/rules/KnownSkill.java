package dev.rpgengine.core.rules;

import lombok.Builder;

/**
 * A skill a unit has.
 *
 * @param level 0 if a hero can't use it yet but can learn it with skill points
 * @param fromLevel the level a hero needs to learn it, or a monster to have it
 */
@Builder(toBuilder = true)
public record KnownSkill(String skill, int level, int fromLevel) {}
