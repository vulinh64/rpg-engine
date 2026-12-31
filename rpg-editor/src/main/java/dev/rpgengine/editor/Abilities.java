package dev.rpgengine.editor;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Attribute;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.content.GameContent;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.NoArgsConstructor;

/**
 * Lets the editor treat all abilities alike: each has at most one thing to choose, such as an
 * element, and at most one value per level.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class Abilities {

  @Builder
  record Choice(String id, String label) {}

  static String label(Class<? extends Ability> type) {
    return switch (type.getSimpleName()) {
      case "Damage" -> "Damage";
      case "Heal" -> "Heal HP";
      case "Restore" -> "Restore RP";
      case "Inflict" -> "Cause status, %";
      case "Cure" -> "Cure status";
      case "Drain" -> "Drain RP, %";
      case "Cast" -> "Cast spell, at level";
      case "Improve" -> "Bonus";
      case "Resist" -> "Resist element";
      case "ResistStatus" -> "Resist status, %";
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
          case "Restore" -> new Ability.Restore(amount);
          case "Inflict" -> Ability.Inflict.builder().chance(amount).build();
          case "Cure" -> new Ability.Cure(null);
          case "Drain" -> new Ability.Drain(amount);
          case "Cast" -> Ability.Cast.builder().build();
          case "Improve" -> Ability.Improve.builder().amount(List.of(1)).build();
          case "Resist" -> Ability.Resist.builder().amount(amount).build();
          case "ResistStatus" -> Ability.ResistStatus.builder().chance(amount).build();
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
      case Ability.Damage _ -> choices(Stream.of(Element.values()));
      case Ability.Resist _ ->
          choices(Stream.of(Element.values()).filter(element -> element != Element.LIFE));
      case Ability.Improve _ -> choices(Stream.of(Attribute.values()));
      case Ability.Inflict _, Ability.Cure _, Ability.ResistStatus _ ->
          content.statuses().stream()
              .map(status -> Choice.builder().id(status.id()).label(status.name()).build())
              .toList();
      case Ability.Cast _ ->
          content.skills().stream()
              .filter(spell -> !spell.id().equals(content.ultimateSkill()))
              .map(spell -> Choice.builder().id(spell.id()).label(spell.name()).build())
              .toList();
      case Ability.Heal _, Ability.Restore _, Ability.Drain _ -> Collections.emptyList();
    };
  }

  static String choice(Ability ability) {
    return switch (ability) {
      case Ability.Damage damage -> name(damage.element());
      case Ability.Resist resist -> name(resist.element());
      case Ability.Improve improve -> name(improve.attribute());
      case Ability.Inflict inflict -> inflict.status();
      case Ability.Cure cure -> cure.status();
      case Ability.ResistStatus resist -> resist.status();
      case Ability.Cast cast -> cast.skill();
      case Ability.Heal _, Ability.Restore _, Ability.Drain _ -> null;
    };
  }

  static Ability withChoice(Ability ability, String id) {
    return switch (ability) {
      case Ability.Damage damage ->
          Ability.Damage.builder().element(Element.valueOf(id)).amount(damage.amount()).build();
      case Ability.Resist resist ->
          Ability.Resist.builder().element(Element.valueOf(id)).amount(resist.amount()).build();
      case Ability.Improve improve ->
          Ability.Improve.builder()
              .attribute(Attribute.valueOf(id))
              .amount(improve.amount())
              .build();
      case Ability.Inflict inflict ->
          Ability.Inflict.builder().status(id).chance(inflict.chance()).build();
      case Ability.Cure _ -> new Ability.Cure(id);
      case Ability.ResistStatus resist ->
          Ability.ResistStatus.builder().status(id).chance(resist.chance()).build();
      case Ability.Cast cast -> Ability.Cast.builder().skill(id).level(cast.level()).build();
      case Ability.Heal _, Ability.Restore _, Ability.Drain _ -> ability;
    };
  }

  static boolean hasValues(Ability ability) {
    return !(ability instanceof Ability.Cure);
  }

  static List<Integer> values(Ability ability) {
    return switch (ability) {
      case Ability.Damage damage -> damage.amount();
      case Ability.Heal heal -> heal.amount();
      case Ability.Restore restore -> restore.amount();
      case Ability.Drain drain -> drain.percent();
      case Ability.Improve improve -> improve.amount();
      case Ability.Resist resist -> resist.amount();
      case Ability.Inflict inflict -> inflict.chance();
      case Ability.ResistStatus resist -> resist.chance();
      case Ability.Cast cast -> List.of(cast.level());
      case Ability.Cure _ -> Collections.emptyList();
    };
  }

  static Ability withValues(Ability ability, List<Integer> values) {
    return switch (ability) {
      case Ability.Damage damage ->
          Ability.Damage.builder().element(damage.element()).amount(values).build();
      case Ability.Heal _ -> new Ability.Heal(values);
      case Ability.Restore _ -> new Ability.Restore(values);
      case Ability.Drain _ -> new Ability.Drain(values);
      case Ability.Improve improve ->
          Ability.Improve.builder().attribute(improve.attribute()).amount(values).build();
      case Ability.Resist resist ->
          Ability.Resist.builder().element(resist.element()).amount(values).build();
      case Ability.Inflict inflict ->
          Ability.Inflict.builder().status(inflict.status()).chance(values).build();
      case Ability.ResistStatus resist ->
          Ability.ResistStatus.builder().status(resist.status()).chance(values).build();
      case Ability.Cast cast ->
          Ability.Cast.builder().skill(cast.skill()).level(values.getFirst()).build();
      case Ability.Cure _ -> ability;
    };
  }

  private static List<Choice> choices(Stream<? extends Enum<?>> values) {
    return values
        .map(value -> Choice.builder().id(value.name()).label(Labels.of(value)).build())
        .toList();
  }

  private static String name(Enum<?> value) {
    return value == null ? null : value.name();
  }
}
