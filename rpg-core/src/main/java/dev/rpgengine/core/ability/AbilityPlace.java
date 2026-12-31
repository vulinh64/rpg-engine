package dev.rpgengine.core.ability;

import dev.rpgengine.core.item.ItemKind;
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
          Ability.Leech.class)),
  CONSUMABLE(List.of(Ability.Heal.class, Ability.Restore.class, Ability.Cure.class)),
  BATTLE_ITEM(List.of(Ability.Cast.class)),
  /** Equipment while it is worn, boosts for good, statuses as long as they last. */
  LASTING(List.of(Ability.Improve.class, Ability.Resist.class, Ability.ResistStatus.class)),
  ON_HIT(List.of(Ability.Damage.class, Ability.Inflict.class));

  private final List<Class<? extends Ability>> allowed;

  public static AbilityPlace of(ItemKind kind) {
    return switch (kind) {
      case CONSUMABLE -> CONSUMABLE;
      case BATTLE -> BATTLE_ITEM;
      case BOOST, EQUIPMENT -> LASTING;
    };
  }

  public boolean allows(Ability ability) {
    return allowed.contains(ability.getClass());
  }
}
