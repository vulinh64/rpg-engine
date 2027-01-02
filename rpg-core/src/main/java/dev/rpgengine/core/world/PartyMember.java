package dev.rpgengine.core.world;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.ExperienceCurve;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillPoints;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.Strike;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.save.SaveGame;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Getter;

/** A hero between battles. */
@Getter
public final class PartyMember {

  /** How many tiles of walking are worth one turn in battle. */
  static final int STEPS_PER_TURN = 10;

  /** Between battles, walking heals only up to this share of the maximum health. */
  private static final int WALKING_HEALTH_PERCENT = 75;

  /** Damage of a weapon held with both hands. */
  private static final int BOTH_HANDS_PERCENT = 150;

  /** Damage of each of two weapons. */
  private static final int MAIN_HAND_PERCENT = 75;

  private static final int OFF_HAND_PERCENT = 50;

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

  /** Which of them an event has taught it, so that the first level has cost no points. */
  @Getter(AccessLevel.NONE)
  private final Set<String> taught = new LinkedHashSet<>();

  /** What permanent boosts have added up to. */
  private Bonus boosts = Bonus.NONE;

  private int level;
  private int experience;
  private int health;
  private int resource;

  /** Skill points the hero has not spent yet. */
  private int skillPoints;

  /** What an item does to the hero for a while, or null. */
  private StatusDefinition effect;

  /** How many tiles the effect lasts. */
  private int effectSteps;

  /** What the hero has caught in a battle and not been cured of. */
  @Getter(AccessLevel.NONE)
  private final Set<StatusDefinition> ailments = new LinkedHashSet<>();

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
   * what the game data has now. The points spent on skills that are no longer the hero's come back.
   * A save from before skill points brings all points unspent.
   *
   * @param ultimateSkill only events teach it, even if an older save doesn't say so; or null
   */
  PartyMember(
      UnitDefinition definition,
      SaveGame.Member saved,
      Map<EquipmentSlot, ItemDefinition> worn,
      StatusDefinition effect,
      List<StatusDefinition> ailments,
      Map<String, SkillDefinition> skills,
      String ultimateSkill,
      int levelCap,
      SkillPoints pointRules) {
    this(definition, saved.level(), skills, levelCap, pointRules);
    this.experience = saved.experience();
    this.boosts = saved.boosts();
    saved.skills().keySet().stream()
        .filter(id -> saved.taught().contains(id) || id.equals(ultimateSkill))
        .filter(skills::containsKey)
        .sorted()
        .forEach(this::learn);
    skillLevels.replaceAll(
        (id, start) ->
            Math.clamp(saved.skills().getOrDefault(id, start), start, skills.get(id).levels()));
    int left = Math.max(0, pointRules.upTo(level) - pointsSpent());
    this.skillPoints = saved.skillPoints() == null ? left : Math.max(left, saved.skillPoints());
    equipment.putAll(worn);
    this.effect = effect;
    this.effectSteps = effect == null ? 0 : saved.effectSteps();
    this.ailments.addAll(ailments);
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
    return armed().toBuilder().skills(known).build();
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

  Set<String> taught() {
    return Collections.unmodifiableSet(taught);
  }

  /** What the skills have cost, without the levels the hero got for free. */
  private int pointsSpent() {
    Map<String, Integer> free = new HashMap<>();
    definition.skills().forEach(known -> free.put(known.skill(), known.level()));
    taught.forEach(id -> free.merge(id, 1, Math::max));
    return skillLevels.entrySet().stream()
        .mapToInt(
            entry ->
                IntStream.rangeClosed(free.get(entry.getKey()) + 1, entry.getValue())
                    .map(skills.get(entry.getKey())::pointsFor)
                    .sum())
        .sum();
  }

  /** Carries over a battle's result; a fallen hero gets up with 1 health. */
  public void recover(int health, int resource) {
    this.health = Math.clamp(health, 1, stats().maxHealth());
    this.resource = Math.clamp(resource, 0, stats().maxResource());
  }

  /** Restores all health and resource, and cures everything. */
  public void rest() {
    ailments.clear();
    health = stats().maxHealth();
    resource = stats().maxResource();
  }

  public boolean isAiling() {
    return !ailments.isEmpty();
  }

  public Set<StatusDefinition> ailments() {
    return Collections.unmodifiableSet(ailments);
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
    if (skillLevel(skill) == 0) {
      taught.add(skill);
    }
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

  /** Whether the hero can put the item there now. */
  public boolean canWear(ItemDefinition item, EquipmentSlot slot) {
    return item.fits(slot) && item.fits(definition.id()) && level >= item.level();
  }

  /** Puts the item on and returns what was in its place. */
  Optional<ItemDefinition> equip(ItemDefinition item, EquipmentSlot slot) {
    Optional<ItemDefinition> previous = Optional.ofNullable(equipment.put(slot, item));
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

  /** Whether the item's effect wouldn't be worth renewing. */
  boolean isUnder(StatusDefinition status) {
    return effect != null && effect.id().equals(status.id());
  }

  void take(StatusDefinition status) {
    effect = status;
    effectSteps = status.turns() * STEPS_PER_TURN;
  }

  void cure(Predicate<StatusDefinition> cured) {
    ailments.removeIf(cured);
  }

  /**
   * One tile. Ailments that hurt cost a point of health, but never the last one. The effect of an
   * item heals up to full health, until it wears off.
   */
  void walk(Dice dice) {
    int lost = (int) ailments.stream().filter(this::isHurtBy).count();
    if (lost > 0) {
      recover(health - lost, resource);
    }
    if (effect == null) {
      return;
    }
    Bonus bonus = effect.bonus();
    recover(
        health + dice.between(bonus.regen(), bonus.regen() + bonus.regenExtra()), resource);
    keepEffect(effectSteps - 1);
  }

  /** What the hero takes into a battle, with the turns left. Ailments start all over. */
  Map<StatusDefinition, Integer> statusesInBattle() {
    Map<StatusDefinition, Integer> statuses = new LinkedHashMap<>();
    ailments.forEach(
        ailment -> statuses.put(ailment, Math.max(ailment.turns(), ailment.mostTurns())));
    if (effect != null) {
      statuses.put(effect, Math.ceilDiv(effectSteps, STEPS_PER_TURN));
    }
    return statuses;
  }

  /** Keeps what outlasts a battle. What has ended or been cured in it is over. */
  void leaveBattle(Map<StatusDefinition, Integer> statuses) {
    effect = null;
    ailments.clear();
    statuses.forEach(
        (status, turns) -> {
          if (status.outlastsBattle() && status.buff()) {
            effect = status;
            keepEffect(turns * STEPS_PER_TURN);
          } else if (status.outlastsBattle()) {
            ailments.add(status);
          }
        });
  }

  private boolean isHurtBy(StatusDefinition ailment) {
    return ailment.healthPercentPerTurn() < 0
        && stats().statusRelief().getOrDefault(ailment.id(), 0) <= 0;
  }

  private void keepEffect(int steps) {
    effectSteps = Math.max(0, steps);
    if (effectSteps == 0) {
      effect = null;
    }
  }

  private Bonus bonus() {
    return bonusWith(equipment.values());
  }

  private Bonus bonusWith(Collection<ItemDefinition> worn) {
    return worn.stream()
        .map(ItemDefinition::bonus)
        .reduce(boosts.plus(SkillDefinition.passives(skillLevels, skills)), Bonus::plus);
  }

  /** With two weapons, each blow has only the strength and the effects of its own. */
  private UnitDefinition armed() {
    ItemDefinition main = equipment.get(EquipmentSlot.WEAPON);
    ItemDefinition other = equipment.get(EquipmentSlot.OFF_HAND);
    if (main == null || other == null || other.slot() != EquipmentSlot.WEAPON) {
      UnitDefinition unit =
          definition.with(bonus()).toBuilder().onHit(onHitWith(equipment.values())).build();
      boolean bothHands = main != null && main.twoHanded() && other == null;
      return bothHands
          ? unit.toBuilder()
              .strikes(List.of(Strike.builder().percent(BOTH_HANDS_PERCENT).build()))
              .build()
          : unit;
    }
    List<ItemDefinition> rest =
        equipment.entrySet().stream()
            .filter(
                worn ->
                    worn.getKey() != EquipmentSlot.WEAPON
                        && worn.getKey() != EquipmentSlot.OFF_HAND)
            .map(Map.Entry::getValue)
            .toList();
    Bonus shared =
        bonusWith(rest).plus(main.bonus().besidesBlows()).plus(other.bonus().besidesBlows());
    return definition.with(shared).toBuilder()
        .onHit(onHitWith(rest))
        .strikes(List.of(blow(main, MAIN_HAND_PERCENT), blow(other, OFF_HAND_PERCENT)))
        .build();
  }

  private List<Ability> onHitWith(Collection<ItemDefinition> worn) {
    return Stream.concat(
            definition.onHit().stream(), worn.stream().flatMap(item -> item.onHit().stream()))
        .toList();
  }

  private static Strike blow(ItemDefinition weapon, int percent) {
    return Strike.builder()
        .percent(percent)
        .bonus(weapon.bonus().ofBlows())
        .onHit(weapon.onHit())
        .build();
  }
}
