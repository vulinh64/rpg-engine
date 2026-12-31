package dev.rpgengine.editor;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.AbilityPlace;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.StatusDefinition;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javafx.scene.Node;
import javafx.scene.layout.FlowPane;

final class StatusForm extends EntryForm<StatusDefinition> {

  private static final int MOST_LEVELS = 10;

  StatusForm(Supplier<GameContent> content) {
    super(content);
  }

  @Override
  protected List<Node> build(StatusDefinition status) {
    LevelGrid grid = new LevelGrid(status.levels());
    if (status.levels() > 1) {
      grid.header();
    }
    grid.abilities(
        "ability",
        status.abilities(),
        AbilityPlace.LASTING,
        game(),
        (id, change) -> edit(id, s -> withAbilities(s, change.apply(s.abilities()))),
        (id, change) -> restructure(id, s -> withAbilities(s, change.apply(s.abilities()))));
    return List.of(
        Fields.heading(status.id()),
        basics(status),
        Fields.labelled("Meanwhile the unit", limits(status)),
        Fields.labelled("Changes while it lasts; bonuses can be negative", grid),
        Fields.labelled("Protection from an element", nullifies(status)),
        Fields.labelled("Ends these statuses and keeps them away", prevents(status)));
  }

  private Node basics(StatusDefinition status) {
    return new FlowPane(
        14,
        12,
        Fields.labelled(
            "Name",
            Fields.text(
                "name",
                status.name(),
                name -> edit("name", s -> s.toBuilder().name(name).build()))),
        Fields.labelled(
            "Turns",
            Fields.number(
                "turns",
                status.turns(),
                turns -> edit("turns", s -> s.toBuilder().turns(turns).build()))),
        Fields.labelled(
            "Up to, if random",
            Fields.number(
                "most-turns",
                status.mostTurns(),
                turns -> edit("most-turns", s -> s.toBuilder().mostTurns(turns).build()))),
        Fields.labelled(
            "Longer",
            Fields.check(
                "longer",
                "+1 turn per 10 intelligence",
                status.longerWithIntelligence(),
                on -> edit("longer", s -> s.toBuilder().longerWithIntelligence(on).build()))),
        Fields.labelled(
            "HP per turn, %",
            Fields.number(
                "health",
                status.healthPercentPerTurn(),
                health ->
                    edit("health", s -> s.toBuilder().healthPercentPerTurn(health).build()))),
        Fields.labelled(
            "Ends when hit, %",
            Fields.number(
                "ends",
                status.endsOnHitPercent(),
                chance -> edit("ends", s -> s.toBuilder().endsOnHitPercent(chance).build()))),
        Fields.labelled(
            "Good or bad",
            Fields.check(
                "buff",
                "Is a buff",
                status.buff(),
                buff -> edit("buff", s -> s.toBuilder().buff(buff).build()))),
        Fields.labelled(
            "After the battle",
            Fields.check(
                "outlasts",
                "Goes on: a buff for a while, others until cured",
                status.outlastsBattle(),
                on -> edit("outlasts", s -> s.toBuilder().outlastsBattle(on).build()))),
        Fields.labelled(
            "Levels, for stronger spells",
            Fields.choice(
                "levels",
                IntStream.rangeClosed(1, Math.max(MOST_LEVELS, status.levels())).boxed().toList(),
                status.levels(),
                String::valueOf,
                levels -> restructure("levels", s -> withLevels(s, levels)))));
  }

  private Node limits(StatusDefinition status) {
    return new FlowPane(
        14,
        8,
        Fields.check(
            "no-action",
            "can't do anything",
            status.preventsAction(),
            on -> edit("no-action", s -> s.toBuilder().preventsAction(on).build())),
        Fields.check(
            "no-move",
            "can't walk",
            status.preventsMove(),
            on -> edit("no-move", s -> s.toBuilder().preventsMove(on).build())),
        Fields.check(
            "no-casting",
            "can't cast spells",
            status.preventsCasting(),
            on -> edit("no-casting", s -> s.toBuilder().preventsCasting(on).build())),
        Fields.check(
            "misses",
            "only hits from behind",
            status.missesUnlessBehind(),
            on -> edit("misses", s -> s.toBuilder().missesUnlessBehind(on).build())));
  }

  private Node nullifies(StatusDefinition status) {
    List<Choice> elements = Choice.withNone(Choice.of(Stream.of(Element.values())));
    return Fields.choice(
        "nullifies",
        elements,
        Choice.find(elements, status.nullifies() == null ? "" : status.nullifies().name()),
        Choice::label,
        choice ->
            edit(
                "nullifies",
                s ->
                    s.toBuilder()
                        .nullifies(
                            choice.equals(Choice.NONE) ? null : Element.valueOf(choice.id()))
                        .build()));
  }

  private Node prevents(StatusDefinition status) {
    FlowPane boxes = new FlowPane(14, 8);
    for (Choice other : Choice.statuses(game())) {
      if (!other.id().equals(status.id())) {
        String field = "prevents-" + other.id();
        boxes
            .getChildren()
            .add(
                Fields.check(
                    field,
                    other.label(),
                    status.prevents().contains(other.id()),
                    on -> edit(field, s -> withPrevented(s, other.id(), on))));
      }
    }
    return boxes;
  }

  private static StatusDefinition withAbilities(StatusDefinition status, List<Ability> abilities) {
    return status.toBuilder().abilities(abilities).build();
  }

  private static StatusDefinition withLevels(StatusDefinition status, int levels) {
    return status.toBuilder()
        .levels(levels)
        .abilities(
            status.abilities().stream()
                .map(ability -> Abilities.resized(ability, levels))
                .toList())
        .build();
  }

  private static StatusDefinition withPrevented(StatusDefinition status, String id, boolean on) {
    Set<String> prevents = new HashSet<>(status.prevents());
    if (on) {
      prevents.add(id);
    } else {
      prevents.remove(id);
    }
    return status.toBuilder().prevents(prevents).build();
  }
}
