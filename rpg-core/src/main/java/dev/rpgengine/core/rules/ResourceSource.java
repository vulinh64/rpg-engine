package dev.rpgengine.core.rules;

/** How a unit refills the resource it casts with. */
public enum ResourceSource {
  /** By draining enemies with skills. */
  DRAINING,
  /** Whenever an enemy is slain. */
  SLAYING
}
