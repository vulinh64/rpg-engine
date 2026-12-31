package dev.rpgengine.core.ability;

import java.util.Set;

/** What damage is made of. */
public enum Element {
  /** Blows and quakes. */
  PHYSICAL,
  FIRE,
  THUNDER,
  ICE,
  HOLY,
  /** Removes health directly: nothing reduces it, but blank units are immune. */
  LIFE,
  /** Reserved for the heroes' ultimate skill. Profits from a weakness to any element. */
  OMNI;

  /** The elements a unit can be weak to. */
  public static final Set<Element> WEAKNESSES = Set.of(FIRE, THUNDER, ICE, HOLY);
}
