package dev.rpgengine.editor;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Attribute;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.StatusDefinition;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Lets the editor treat all abilities alike: each has at most one thing to choose, such as an
 * element, and at most one value per level.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class Abilities {

  static String label(Class<? extends Ability> type) {
    return switch (type.getSimpleName()) {
      case "Damage" -> "Damage";
      case "Heal" -> "Heal HP";
      case "HealMore" -> "Heal up to more HP";
      case "Restore" -> "Restore RP";
      case "Inflict" -> "Cause status, %";
      case "Cure" -> "Cure status";
      case "Cleanse" -> "Cure all ailments";
      case "Drain" -> "Drain RP, %";
      case "Leech" -> "Drain HP, %";
      case "Dispel" -> "End all buffs";
      case "Kill" -> "Death, %";
      case "Cast" -> "Cast spell, at level";
      case "Improve" -> "Bonus";
      case "Resist" -> "Resist element";
      case "ResistStatus" -> "Resist status, %";
      case "Relieve" -> "Less HP lost to status";
      case "Shorten" -> "Fewer turns of status";
      case "Expose" -> "Weak to element";
      default -> type.getSimpleName();
    };
  }

  /** A new ability of the type that works at once, if the game has what it needs. */
  static Ability create(Class<? extends Ability> type, GameContent content) {
    List<Integer> amount = List.of(10);
    Ability blank =
        switch (type.getSimpleName()) {
          case "Damage" -> Ability.Damage.builder().amount(amount).build();
          case "Heal" -> new Ability.Heal(amount);
          case "HealMore" -> new Ability.HealMore(amount);
          case "Restore" -> new Ability.Restore(amount);
          case "Inflict" -> Ability.Inflict.builder().chance(amount).build();
          case "Cure" -> new Ability.Cure(null);
          case "Cleanse" -> new Ability.Cleanse();
          case "Expose" -> new Ability.Expose(null);
          case "Drain" -> new Ability.Drain(amount);
          case "Leech" -> new Ability.Leech(amount);
          case "Dispel" -> new Ability.Dispel();
          case "Kill" -> new Ability.Kill(amount);
          case "Cast" -> Ability.Cast.builder().build();
          case "Improve" -> Ability.Improve.builder().amount(List.of(1)).build();
          case "Resist" -> Ability.Resist.builder().amount(amount).build();
          case "ResistStatus" -> Ability.ResistStatus.builder().chance(amount).build();
          case "Relieve" -> Ability.Relieve.builder().amount(List.of(1)).build();
          case "Shorten" -> Ability.Shorten.builder().turns(List.of(1)).build();
          default -> throw new IllegalArgumentException(type.getName());
        };
    return choices(blank, content).stream()
        .findFirst()
        .map(choice -> withChoice(blank, choice.id()))
        .orElse(blank);
  }

  /** What can be chosen; empty if the ability has nothing to choose. */
  static List<Choice> choices(Ability ability, GameContent content) {
    return switch (ability) {
      case Ability.Damage _ -> Choice.of(Stream.of(Element.values()));
      case Ability.Resist _ ->
          Choice.of(Stream.of(Element.values()).filter(element -> element != Element.LIFE));
      case Ability.Improve _ -> Choice.of(Stream.of(Attribute.values()));
      case Ability.Expose _ ->
          Choice.of(Stream.of(Element.values()).filter(Element.WEAKNESSES::contains));
      case Ability.Inflict _,
          Ability.Cure _,
          Ability.ResistStatus _,
          Ability.Relieve _,
          Ability.Shorten _ ->
          Choice.statuses(content);
      case Ability.Cast _ -> Choice.spells(content);
      case Ability.Heal _,
          Ability.HealMore _,
          Ability.Restore _,
          Ability.Drain _,
          Ability.Leech _,
          Ability.Dispel _,
          Ability.Cleanse _,
          Ability.Kill _ ->
          Collections.emptyList();
    };
  }

  static String choice(Ability ability) {
    return switch (ability) {
      case Ability.Damage damage -> name(damage.element());
      case Ability.Resist resist -> name(resist.element());
      case Ability.Expose expose -> name(expose.element());
      case Ability.Improve improve -> name(improve.attribute());
      case Ability.Inflict inflict -> inflict.status();
      case Ability.Cure cure -> cure.status();
      case Ability.ResistStatus resist -> resist.status();
      case Ability.Relieve relieve -> relieve.status();
      case Ability.Shorten shorten -> shorten.status();
      case Ability.Cast cast -> cast.skill();
      case Ability.Heal _,
          Ability.HealMore _,
          Ability.Restore _,
          Ability.Drain _,
          Ability.Leech _,
          Ability.Dispel _,
          Ability.Cleanse _,
          Ability.Kill _ ->
          null;
    };
  }

  static Ability withChoice(Ability ability, String id) {
    return switch (ability) {
      case Ability.Damage damage ->
          Ability.Damage.builder().element(Element.valueOf(id)).amount(damage.amount()).build();
      case Ability.Resist resist ->
          Ability.Resist.builder().element(Element.valueOf(id)).amount(resist.amount()).build();
      case Ability.Expose _ -> new Ability.Expose(Element.valueOf(id));
      case Ability.Improve improve ->
          Ability.Improve.builder()
              .attribute(Attribute.valueOf(id))
              .amount(improve.amount())
              .build();
      case Ability.Inflict inflict -> inflict.toBuilder().status(id).build();
      case Ability.Cure _ -> new Ability.Cure(id);
      case Ability.ResistStatus resist ->
          Ability.ResistStatus.builder().status(id).chance(resist.chance()).build();
      case Ability.Relieve relieve ->
          Ability.Relieve.builder().status(id).amount(relieve.amount()).build();
      case Ability.Shorten shorten ->
          Ability.Shorten.builder().status(id).turns(shorten.turns()).build();
      case Ability.Cast cast -> Ability.Cast.builder().skill(id).level(cast.level()).build();
      case Ability.Heal _,
          Ability.HealMore _,
          Ability.Restore _,
          Ability.Drain _,
          Ability.Leech _,
          Ability.Dispel _,
          Ability.Cleanse _,
          Ability.Kill _ ->
          ability;
    };
  }

  static boolean hasValues(Ability ability) {
    return switch (ability) {
      case Ability.Cure _, Ability.Dispel _, Ability.Cleanse _, Ability.Expose _ -> false;
      default -> true;
    };
  }

  static List<Integer> values(Ability ability) {
    return switch (ability) {
      case Ability.Damage damage -> damage.amount();
      case Ability.Heal heal -> heal.amount();
      case Ability.HealMore heal -> heal.most();
      case Ability.Restore restore -> restore.amount();
      case Ability.Drain drain -> drain.percent();
      case Ability.Leech leech -> leech.percent();
      case Ability.Improve improve -> improve.amount();
      case Ability.Resist resist -> resist.amount();
      case Ability.Inflict inflict -> inflict.chance();
      case Ability.ResistStatus resist -> resist.chance();
      case Ability.Relieve relieve -> relieve.amount();
      case Ability.Shorten shorten -> shorten.turns();
      case Ability.Cast cast -> List.of(cast.level());
      case Ability.Kill kill -> kill.chance();
      case Ability.Cure _, Ability.Dispel _, Ability.Cleanse _, Ability.Expose _ ->
          Collections.emptyList();
    };
  }

  static Ability withValues(Ability ability, List<Integer> values) {
    return switch (ability) {
      case Ability.Damage damage ->
          Ability.Damage.builder().element(damage.element()).amount(values).build();
      case Ability.Heal _ -> new Ability.Heal(values);
      case Ability.HealMore _ -> new Ability.HealMore(values);
      case Ability.Restore _ -> new Ability.Restore(values);
      case Ability.Drain _ -> new Ability.Drain(values);
      case Ability.Leech _ -> new Ability.Leech(values);
      case Ability.Improve improve ->
          Ability.Improve.builder().attribute(improve.attribute()).amount(values).build();
      case Ability.Resist resist ->
          Ability.Resist.builder().element(resist.element()).amount(values).build();
      case Ability.Inflict inflict -> inflict.toBuilder().chance(values).build();
      case Ability.ResistStatus resist ->
          Ability.ResistStatus.builder().status(resist.status()).chance(values).build();
      case Ability.Relieve relieve ->
          Ability.Relieve.builder().status(relieve.status()).amount(values).build();
      case Ability.Shorten shorten ->
          Ability.Shorten.builder().status(shorten.status()).turns(values).build();
      case Ability.Cast cast ->
          Ability.Cast.builder().skill(cast.skill()).level(values.getFirst()).build();
      case Ability.Kill _ -> new Ability.Kill(values);
      case Ability.Cure _, Ability.Dispel _, Ability.Cleanse _, Ability.Expose _ -> ability;
    };
  }

  /** The ability for another number of levels. */
  static Ability resized(Ability ability, int levels) {
    Ability resized = withValues(ability, LevelValues.resized(values(ability), levels));
    return resized instanceof Ability.Inflict inflict
        ? inflict.toBuilder()
            .strength(LevelValues.resized(inflict.strength(), levels))
            .build()
        : resized;
  }

  /** How many levels the status has that the ability causes; 1 for other abilities. */
  static int strengths(Ability ability, GameContent content) {
    return switch (ability) {
      case Ability.Inflict inflict ->
          content.statuses().stream()
              .filter(status -> status.id().equals(inflict.status()))
              .mapToInt(StatusDefinition::levels)
              .findFirst()
              .orElse(1);
      default -> 1;
    };
  }

  private static String name(Enum<?> value) {
    return value == null ? null : value.name();
  }
}
