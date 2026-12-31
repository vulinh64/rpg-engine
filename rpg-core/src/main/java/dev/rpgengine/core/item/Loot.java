package dev.rpgengine.core.item;

import lombok.Builder;

/** An item an enemy carries, with the percent chance of getting it. */
@Builder
public record Loot(String item, int chance) {}
