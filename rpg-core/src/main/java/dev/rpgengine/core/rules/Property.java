package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Element;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** What kind of being a unit is. A unit can have several. */
@Getter
@RequiredArgsConstructor
public enum Property {
  /** Healing spells harm it by as much as they would heal, whoever casts them. */
  UNDEAD("Undead", Element.FIRE),
  /** Goes with units that regenerate; how much is {@link UnitDefinition#regenPercent()}. */
  REGEN("Regen", Element.FIRE),
  STEEL("Steel", Element.THUNDER),
  FIERY("Fiery", Element.ICE),
  /** There is no life in it: spells of {@link Element#LIFE} fail, and there is nothing to drain. */
  BLANK("Blank", null),
  /** Only for heroes: spells do less damage to them, except that of {@link Element#LIFE}. */
  HERO("Hero", null);

  private final String label;

  /** The element it makes a unit weak to, or null. */
  private final Element weakness;
}
