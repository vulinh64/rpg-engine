package dev.rpgengine.core.item;

/** The places where a hero wears something. */
public enum EquipmentSlot {
  WEAPON,
  /** For a shield, or a second weapon that {@link ItemDefinition#eitherHand} allows. */
  OFF_HAND,
  HEAD,
  BODY,
  BOOTS
}
