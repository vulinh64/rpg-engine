package dev.rpgengine.core.rules;

import lombok.Builder;

/**
 * A skill a unit has.
 *
 * @param level 0 if a hero can't use it yet but can learn it with skill points
 */
@Builder
public record KnownSkill(String skill, int level) {}
