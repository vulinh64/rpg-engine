package dev.rpgengine.core.world;

import lombok.Builder;

/**
 * A hero who has reached a higher level.
 *
 * @param level the new level
 * @param skillPoints what the hero got for it
 */
@Builder
public record LevelUp(String name, int level, int skillPoints) {}
