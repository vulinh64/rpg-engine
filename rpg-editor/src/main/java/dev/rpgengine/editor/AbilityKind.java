package dev.rpgengine.editor;

import dev.rpgengine.core.ability.Ability;
import java.util.List;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The kinds of ability, as the editor shows and creates them. */
@Getter
@RequiredArgsConstructor
enum AbilityKind {
  DAMAGE("Damage", Ability.Damage.builder().amount(List.of(10)).build()),
  HEAL("Heal HP", new Ability.Heal(List.of(10))),
  HEAL_MORE("Heal up to more HP", new Ability.HealMore(List.of(10))),
  RESTORE("Restore RP", new Ability.Restore(List.of(10))),
  INFLICT("Cause status, %", Ability.Inflict.builder().chance(List.of(10)).build()),
  CURE("Cure status", new Ability.Cure(null)),
  CLEANSE("Cure all ailments", new Ability.Cleanse()),
  DRAIN("Drain RP, %", new Ability.Drain(List.of(10))),
  LEECH("Drain HP, %", new Ability.Leech(List.of(10))),
  DISPEL("End all buffs", new Ability.Dispel()),
  KILL("Death, %", new Ability.Kill(List.of(10))),
  CAST("Cast spell, at level", Ability.Cast.builder().build()),
  IMPROVE("Bonus", Ability.Improve.builder().amount(List.of(1)).build()),
  RESIST("Resist element", Ability.Resist.builder().amount(List.of(10)).build()),
  RESIST_STATUS("Resist status, %", Ability.ResistStatus.builder().chance(List.of(10)).build()),
  RELIEVE("Less HP lost to status", Ability.Relieve.builder().amount(List.of(1)).build()),
  SHORTEN("Fewer turns of status", Ability.Shorten.builder().turns(List.of(1)).build()),
  EXPOSE("Weak to element", new Ability.Expose(null));

  private final String label;

  /** A new one, before anything is chosen for it. */
  private final Ability blank;

  static AbilityKind of(Class<? extends Ability> type) {
    return Stream.of(values())
        .filter(kind -> kind.blank.getClass() == type)
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("No kind for " + type.getName()));
  }
}
