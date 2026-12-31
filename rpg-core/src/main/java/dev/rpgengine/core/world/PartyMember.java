package dev.rpgengine.core.world;

import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.rules.ExperienceCurve;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.save.SaveGame;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;

/** A hero between battles. */
@Getter
public final class PartyMember {

  private final UnitDefinition definition;
  private final int levelCap;

  @Getter(AccessLevel.NONE)
  private final Map<EquipmentSlot, ItemDefinition> equipment = new EnumMap<>(EquipmentSlot.class);

  /** What permanent boosts have added up to. */
  private Bonus boosts = Bonus.NONE;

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
  PartyMember(
      UnitDefinition definition,
      SaveGame.Member saved,
      Collection<ItemDefinition> worn,
      int levelCap) {
    this(definition, saved.level(), levelCap);
    this.experience = saved.experience();
    this.boosts = saved.boosts();
    worn.forEach(item -> equipment.put(item.slot(), item));
    recover(saved.health(), saved.resource());
  }

  public Stats stats() {
    return definition.growth().at(level, levelCap).with(bonus());
  }

  /** The hero as it fights, with everything it wears. */
  public UnitDefinition equipped() {
    return definition.with(bonus());
  }

  public Map<EquipmentSlot, ItemDefinition> equipment() {
    return Collections.unmodifiableMap(equipment);
  }

  /** Carries over a battle's result; a fallen hero gets up with 1 health. */
  public void recover(int health, int resource) {
    this.health = Math.clamp(health, 1, stats().maxHealth());
    this.resource = Math.clamp(resource, 0, stats().maxResource());
  }

  /** Restores all health and resource. */
  public void rest() {
    health = stats().maxHealth();
    resource = stats().maxResource();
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
      rest();
    }
    return level - before;
  }

  /** Puts the item on and returns what was in its place. */
  Optional<ItemDefinition> equip(ItemDefinition item) {
    Optional<ItemDefinition> previous = Optional.ofNullable(equipment.put(item.slot(), item));
    recover(health, resource);
    return previous;
  }

  Optional<ItemDefinition> unequip(EquipmentSlot slot) {
    Optional<ItemDefinition> previous = Optional.ofNullable(equipment.remove(slot));
    recover(health, resource);
    return previous;
  }

  /** Makes the hero stronger for good. Added health and resource are there at once. */
  void boost(Bonus bonus) {
    Stats before = stats();
    boosts = boosts.plus(bonus);
    recover(
        health + stats().maxHealth() - before.maxHealth(),
        resource + stats().maxResource() - before.maxResource());
  }

  private Bonus bonus() {
    return equipment.values().stream().map(ItemDefinition::bonus).reduce(boosts, Bonus::plus);
  }
}
