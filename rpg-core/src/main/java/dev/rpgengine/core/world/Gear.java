package dev.rpgengine.core.world;

/** What the heroes hold in the arena. */
public enum Gear {
  /** What they start the game with, whatever their level. */
  STARTING,
  /** The latest weapons of their level, with a shield or a second weapon where they can use one. */
  BOTH_HANDS,
  /** The latest weapon of their level and nothing in the other hand. */
  ONE_WEAPON,
  /** The latest weapons, shields and armor of their level, which takes much money to have. */
  EVERYTHING
}
