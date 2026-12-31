package dev.rpgengine.editor;

import atlantafx.base.theme.Styles;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.AbilityPlace;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

final class SpellForm extends EntryForm<SkillDefinition> {

  private static final int MOST_LEVELS = 10;

  /** One per level; none if the spell covers a single tile. */
  private final List<AreaPreview> previews = new ArrayList<>();

  SpellForm(Supplier<GameContent> content) {
    super(content);
  }

  @Override
  protected List<Node> build(SkillDefinition spell) {
    List<Node> nodes = new ArrayList<>();
    nodes.add(Fields.heading(spell.id()));
    if (spell.id().equals(game().ultimateSkill())) {
      Label note = new Label("The ultimate spell: only for heroes, and only an event teaches it.");
      note.getStyleClass().add(Styles.WARNING);
      nodes.add(note);
    }
    nodes.add(basics(spell));
    nodes.add(grid(spell));
    drawPreviews(spell);
    return nodes;
  }

  /** The range and the target decide whether the caster is in the middle. */
  @Override
  protected void edit(String field, UnaryOperator<SkillDefinition> change) {
    super.edit(field, change);
    if (previews.size() == entry().levels()) {
      drawPreviews(entry());
    }
  }

  private void drawPreviews(SkillDefinition spell) {
    for (int i = 0; i < previews.size(); i++) {
      int level = i + 1;
      boolean aroundCaster =
          spell.target() == SkillTarget.SELF || LevelValues.at(spell.range(), level, 0) == 0;
      previews.get(i).draw(spell.shape(), sizeAt(spell, level), aroundCaster);
    }
  }

  private Node basics(SkillDefinition spell) {
    return new FlowPane(
        14,
        12,
        Fields.labelled(
            "Name",
            Fields.text(
                "name", spell.name(), name -> edit("name", s -> s.toBuilder().name(name).build()))),
        Fields.labelled(
            "Target",
            Fields.choice(
                "target",
                List.of(SkillTarget.values()),
                spell.target(),
                Labels::of,
                target -> edit("target", s -> s.toBuilder().target(target).build()))),
        Fields.labelled(
            "Shape",
            Fields.choice(
                "shape",
                List.of(AreaShape.values()),
                spell.shape(),
                Labels::of,
                shape -> restructure("shape", s -> withShape(s, shape)))),
        Fields.labelled(
            "Levels",
            Fields.choice(
                "levels",
                IntStream.rangeClosed(1, Math.max(MOST_LEVELS, spell.levels())).boxed().toList(),
                spell.levels(),
                String::valueOf,
                levels -> restructure("levels", s -> withLevels(s, levels)))));
  }

  private Node grid(SkillDefinition spell) {
    LevelGrid grid = new LevelGrid(spell.levels());
    grid.header();
    grid.numbers(
        "Skill points",
        "points",
        spell.points(),
        1,
        (id, change) -> edit(id, s -> s.toBuilder().points(change.apply(s.points())).build()));
    grid.numbers(
        "Cost, RP",
        "cost",
        spell.cost(),
        0,
        (id, change) -> edit(id, s -> s.toBuilder().cost(change.apply(s.cost())).build()));
    grid.numbers(
        "Range",
        "range",
        spell.range(),
        0,
        (id, change) -> edit(id, s -> s.toBuilder().range(change.apply(s.range())).build()));
    previews.clear();
    if (spell.shape() != AreaShape.SINGLE) {
      grid.cells("Size", level -> size(spell, level));
      grid.cells(
          "Area",
          _ -> {
            previews.add(new AreaPreview());
            return previews.getLast();
          });
    }
    grid.abilities(
        "ability",
        spell.abilities(),
        AbilityPlace.SPELL,
        game(),
        (id, change) -> edit(id, s -> withAbilities(s, change.apply(s.abilities()))),
        (id, change) -> restructure(id, s -> withAbilities(s, change.apply(s.abilities()))));
    return grid;
  }

  private Node size(SkillDefinition spell, int level) {
    String id = "size-" + level;
    AreaShape shape = spell.shape();
    return Fields.choice(
        id,
        IntStream.rangeClosed(shape.getSmallest(), shape.getLargest()).boxed().toList(),
        sizeAt(spell, level),
        String::valueOf,
        size ->
            restructure(
                id,
                s ->
                    s.toBuilder()
                        .size(
                            LevelValues.with(
                                s.size(), level, size, s.levels(), shape.getSmallest()))
                        .build()));
  }

  private static int sizeAt(SkillDefinition spell, int level) {
    AreaShape shape = spell.shape();
    int size = LevelValues.at(spell.size(), level, shape.getSmallest());
    return Math.clamp(size, shape.getSmallest(), shape.getLargest());
  }

  private static SkillDefinition withAbilities(SkillDefinition spell, List<Ability> abilities) {
    return spell.toBuilder().abilities(abilities).build();
  }

  /** Starts with the smallest size that is more than a single tile. */
  private static SkillDefinition withShape(SkillDefinition spell, AreaShape shape) {
    return spell.toBuilder()
        .shape(shape)
        .size(
            shape == AreaShape.SINGLE
                ? Collections.emptyList()
                : List.of(shape.getSmallest() + 1))
        .build();
  }

  private static SkillDefinition withLevels(SkillDefinition spell, int levels) {
    return spell.toBuilder()
        .levels(levels)
        .points(LevelValues.resized(spell.points(), levels))
        .cost(LevelValues.resized(spell.cost(), levels))
        .range(LevelValues.resized(spell.range(), levels))
        .size(LevelValues.resized(spell.size(), levels))
        .abilities(
            spell.abilities().stream()
                .map(
                    ability ->
                        Abilities.withValues(
                            ability, LevelValues.resized(Abilities.values(ability), levels)))
                .toList())
        .build();
  }
}
