package dev.rpgengine.core.item;

public enum ItemKind {
  /** Heals, restores or cures one ally, in battle and outside. */
  CONSUMABLE,
  /** Sets off a skill for free. Only of use in battle. */
  BATTLE,
  /** Makes one hero stronger for good. Can't be used in battle. */
  BOOST,
  /** Worn by a hero. */
  EQUIPMENT
}
