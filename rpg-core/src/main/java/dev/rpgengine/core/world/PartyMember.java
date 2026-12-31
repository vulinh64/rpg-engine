package dev.rpgengine.core.world;

import dev.rpgengine.core.rules.ExperienceCurve;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.save.SaveGame;
import lombok.Getter;

/** A hero between battles. */
@Getter
public final class PartyMember {

  private final UnitDefinition definition;
  private final int levelCap;
  private int level;
  private int experience;
  private int health;
  private int resource;

  public PartyMember(UnitDefinition definition, int level, int levelCap) {
    this.definition = definition;
    this.level = level;
    this.levelCap = levelCap;
    this.health = stats().maxHealth();
    this.resource = stats().maxResource();
  }

  /** A hero from a save. Health and resource are limited to what the hero can have now. */
  PartyMember(UnitDefinition definition, SaveGame.Member saved, int levelCap) {
    this(definition, saved.level(), levelCap);
    this.experience = saved.experience();
    recover(saved.health(), saved.resource());
  }

  public Stats stats() {
    return definition.growth().at(level, levelCap);
  }

  /** Carries over a battle's result; a fallen hero gets up with 1 health. */
  public void recover(int health, int resource) {
    this.health = Math.clamp(health, 1, stats().maxHealth());
    this.resource = Math.clamp(resource, 0, stats().maxResource());
  }

  public void addResource(int amount) {
    resource = Math.clamp((long) resource + amount, 0, stats().maxResource());
  }

  /** Returns the number of levels gained. A level-up restores health and resource. */
  public int gainExperience(int amount, ExperienceCurve curve) {
    int before = level;
    experience += amount;
    while (level < levelCap && experience >= curve.toNext(level)) {
      experience -= curve.toNext(level);
      level++;
    }
    if (level > before) {
      health = stats().maxHealth();
      resource = stats().maxResource();
    }
    return level - before;
  }
}
