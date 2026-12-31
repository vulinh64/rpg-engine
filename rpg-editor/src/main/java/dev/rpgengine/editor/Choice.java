package dev.rpgengine.editor;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.rules.SkillDefinition;
import java.util.List;
import java.util.stream.Stream;
import lombok.Builder;

/** Something to pick from a list. */
@Builder
record Choice(String id, String label) {

  static final Choice NONE = builder().id("").label("None").build();

  static List<Choice> of(Stream<? extends Enum<?>> values) {
    return values
        .map(value -> builder().id(value.name()).label(Labels.of(value)).build())
        .toList();
  }

  static List<Choice> statuses(GameContent content) {
    return content.statuses().stream()
        .map(status -> builder().id(status.id()).label(status.name()).build())
        .toList();
  }

  static List<Choice> items(GameContent content) {
    return items(content.items());
  }

  static List<Choice> items(List<ItemDefinition> items) {
    return items.stream()
        .map(item -> builder().id(item.id()).label(item.name()).build())
        .toList();
  }

  /** All spells except the ultimate one, which nothing but an event can give. */
  static List<Choice> spells(GameContent content) {
    return content.skills().stream()
        .filter(spell -> !spell.id().equals(content.ultimateSkill()))
        .map(Choice::of)
        .toList();
  }

  static List<Choice> withNone(List<Choice> choices) {
    return Stream.concat(Stream.of(NONE), choices.stream()).toList();
  }

  /** The one with the id, or null. */
  static Choice find(List<Choice> choices, String id) {
    return choices.stream().filter(choice -> choice.id().equals(id)).findFirst().orElse(null);
  }

  private static Choice of(SkillDefinition spell) {
    return builder().id(spell.id()).label(spell.name()).build();
  }
}
