package dev.rpgengine.core.rules;

/** How a unit refills the resource it casts with. */
public enum ResourceSource {
  /** By draining living victims, in battle or on the map. */
  FEEDING,
  /** Whenever anything is slain. */
  SLAYING
}
