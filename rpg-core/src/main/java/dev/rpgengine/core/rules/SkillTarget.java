package dev.rpgengine.core.rules;

public enum SkillTarget {
  ENEMY,
  ALLY,
  /** Centred on the caster and affecting allies. */
  SELF,
  /** Not cast at all: whoever has learned the skill always profits from it. */
  PASSIVE
}
