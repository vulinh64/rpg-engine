package dev.rpgengine.core.world;

/** How well the heroes know their skills in the arena. */
public enum Training {
  /** The way they start the game, whatever their level. */
  BEGINNER,
  /** With their level's skill points spent, on the skills listed first before the others. */
  POINTS_SPENT,
  /** Everything at its highest level, the ultimate skill included. */
  MASTER
}
