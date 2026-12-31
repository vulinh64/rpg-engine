package dev.rpgengine.core.world;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.rules.ExperienceCurve;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillPoints;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.save.SaveGame;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Getter;

/** A hero between battles. */
@Getter
public final class PartyMember {

  /** Between battles, walking heals only up to this share of the maximum health. */
  private static final int WALKING_HEALTH_PERCENT = 75;

  private final UnitDefinition definition;
  private final int levelCap;
  private final SkillPoints pointRules;

  @Getter(AccessLevel.NONE)
  private final Map<String, SkillDefinition> skills;

  @Getter(AccessLevel.NONE)
  private final Map<EquipmentSlot, ItemDefinition> equipment = new EnumMap<>(EquipmentSlot.class);

  /** What the hero knows or can learn with points, then what events have taught it. */
  @Getter(AccessLevel.NONE)
  private final Map<String, Integer> skillLevels = new LinkedHashMap<>();

  /** What permanent boosts have added up to. */
  private Bonus boosts = Bonus.NONE;

  private int level;
  private int experience;
  private int health;
  private int resource;

  /** Skill points the hero has not spent yet. */
  private int skillPoints;

  public PartyMember(
      UnitDefinition definition,
      int level,
      Map<String, SkillDefinition> skills,
      int levelCap,
      SkillPoints pointRules) {
    this.definition = definition;
    this.level = level;
    this.skills = Map.copyOf(skills);
    this.levelCap = levelCap;
    this.pointRules = pointRules;
    this.skillPoints = pointRules.upTo(level);
    definition.skills().forEach(known -> skillLevels.put(known.skill(), known.level()));
    this.health = stats().maxHealth();
    this.resource = stats().maxResource();
  }

  /**
   * A hero from a save. Health and resource are limited to what the hero can have now, and skills to
   * what the game data has now. A save from before skill points brings all points unspent.
   */
  PartyMember(
      UnitDefinition definition,
      SaveGame.Member saved,
      Collection<ItemDefinition> worn,
      Map<String, SkillDefinition> skills,
      int levelCap,
      SkillPoints pointRules) {
    this(definition, saved.level(), skills, levelCap, pointRules);
    this.experience = saved.experience();
    this.boosts = saved.boosts();
    if (saved.skillPoints() != null) {
      this.skillPoints = saved.skillPoints();
    }
    skillLevels.replaceAll(
        (id, start) ->
            Math.clamp(saved.skills().getOrDefault(id, start), start, skills.get(id).levels()));
    saved.skills().entrySet().stream()
        .filter(entry -> entry.getValue() > 0 && skills.containsKey(entry.getKey()))
        .sorted(Map.Entry.comparingByKey())
        .forEach(
            entry ->
                skillLevels.putIfAbsent(
                    entry.getKey(),
                    Math.min(entry.getValue(), skills.get(entry.getKey()).levels())));
    worn.forEach(item -> equipment.put(item.slot(), item));
    recover(saved.health(), saved.resource());
  }

  public Stats stats() {
    return definition.growth().at(level, levelCap).with(bonus());
  }

  /** The hero as it fights, with everything it wears and has learned. */
  public UnitDefinition equipped() {
    List<KnownSkill> known =
        skillLevels.entrySet().stream()
            .map(
                entry ->
                    KnownSkill.builder().skill(entry.getKey()).level(entry.getValue()).build())
            .toList();
    List<Ability> onHit =
        Stream.concat(
                definition.onHit().stream(),
                equipment.values().stream().flatMap(item -> item.onHit().stream()))
            .toList();
    return definition.with(bonus()).toBuilder().skills(known).onHit(onHit).build();
  }

  /** The level of a skill; 0 if the hero hasn't learned it. */
  public int skillLevel(String skill) {
    return skillLevels.getOrDefault(skill, 0);
  }

  public Map<String, Integer> skillLevels() {
    return Collections.unmodifiableMap(skillLevels);
  }

  /** The level the hero needs to have to learn the skill. */
  public int levelToLearn(String skill) {
    return definition.skills().stream()
        .filter(known -> known.skill().equals(skill))
        .mapToInt(KnownSkill::fromLevel)
        .findFirst()
        .orElse(0);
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

  /** What regeneration does for the hero after a while of walking. */
  void regenerate() {
    Stats now = stats();
    int most = now.maxHealth() * WALKING_HEALTH_PERCENT / 100;
    if (health < most) {
      health = Math.clamp((long) health + now.regen(), health, most);
    }
  }

  /** Learns the first level of a skill, if the hero doesn't know it yet. */
  public void learn(String skill) {
    skillLevels.merge(skill, 1, Math::max);
  }

  /** Returns the number of levels gained. A level-up restores health and resource. */
  public int gainExperience(int amount, ExperienceCurve curve) {
    int before = level;
    experience += amount;
    while (level < levelCap && experience >= curve.toNext(level)) {
      experience -= curve.toNext(level);
      level++;
      skillPoints += pointRules.forReaching(level);
    }
    if (level > before) {
      rest();
    }
    return level - before;
  }

  /** Knows everything there is to its skills; for trying things out. */
  void master(Map<String, SkillDefinition> skills) {
    skillLevels.replaceAll((id, _) -> skills.get(id).levels());
  }

  void raiseSkill(String skill, int points) {
    skillPoints -= points;
    skillLevels.merge(skill, 1, Integer::sum);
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
    return equipment.values().stream()
        .map(ItemDefinition::bonus)
        .reduce(boosts.plus(SkillDefinition.passives(skillLevels, skills)), Bonus::plus);
  }
}
