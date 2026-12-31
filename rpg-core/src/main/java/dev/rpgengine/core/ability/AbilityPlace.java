package dev.rpgengine.core.ability;

import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.SkillTarget;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Where abilities are used, and which ones work there. */
@Getter
@RequiredArgsConstructor
public enum AbilityPlace {
  SPELL(
      List.of(
          Ability.Damage.class,
          Ability.Heal.class,
          Ability.Restore.class,
          Ability.Inflict.class,
          Ability.Cure.class,
          Ability.Drain.class,
          Ability.Dispel.class,
          Ability.Kill.class,
          Ability.Leech.class,
          Ability.Cleanse.class)),
  CONSUMABLE(
      List.of(
          Ability.Heal.class,
          Ability.Restore.class,
          Ability.Cure.class,
          Ability.HealMore.class,
          Ability.Cleanse.class,
          Ability.Inflict.class)),
  BATTLE_ITEM(List.of(Ability.Cast.class)),
  /** Equipment while it is worn, boosts and passive skills for good, statuses while they last. */
  LASTING(
      List.of(
          Ability.Improve.class,
          Ability.Resist.class,
          Ability.ResistStatus.class,
          Ability.Relieve.class,
          Ability.Shorten.class,
          Ability.Expose.class)),
  ON_HIT(List.of(Ability.Damage.class, Ability.Inflict.class));

  private final List<Class<? extends Ability>> allowed;

  public static AbilityPlace of(ItemKind kind) {
    return switch (kind) {
      case CONSUMABLE -> CONSUMABLE;
      case BATTLE -> BATTLE_ITEM;
      case BOOST, EQUIPMENT -> LASTING;
    };
  }

  public static AbilityPlace of(SkillTarget target) {
    return target == SkillTarget.PASSIVE ? LASTING : SPELL;
  }

  public boolean allows(Ability ability) {
    return allowed.contains(ability.getClass());
  }
}
