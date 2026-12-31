package dev.rpgengine.editor;

import dev.rpgengine.core.ability.AbilityPlace;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.Loot;
import dev.rpgengine.core.rules.Growth;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.StatCurve;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.rules.UnitDefinition.UnitDefinitionBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** The controls for a hero or a monster. */
final class UnitForm extends EntryForm<UnitDefinition> {

  private static final int NEW_CHANCE = 20;
  private static final StatCurve NO_HEALTH = StatCurve.builder().curve(100).build();

  private final boolean hero;
  private StatPreview preview;

  UnitForm(Supplier<GameContent> content, boolean hero) {
    super(content);
    this.hero = hero;
  }

  @Override
  protected List<Node> build(UnitDefinition unit) {
    List<Node> nodes = new ArrayList<>();
    nodes.add(Fields.heading(unit.id()));
    nodes.add(basics(unit));
    if (unit.growth() == null) {
      preview = null;
    } else {
      nodes.add(Fields.heading("Growth"));
      nodes.add(growth(unit.growth()));
      int level = preview == null ? 1 : preview.level();
      preview = new StatPreview(unit, game().levelCap(), level);
      nodes.add(preview);
    }
    nodes.add(Fields.heading("Fighting"));
    nodes.add(fighting(unit));
    nodes.add(Fields.labelled("What every hit does on top", onHit(unit)));
    nodes.add(Fields.heading("Spells"));
    nodes.add(
        Fields.muted(
            hero
                ? "Level 0 has to be learned with skill points first."
                : "The computer casts what does most, and of equals the first."));
    nodes.add(spells(unit));
    nodes.add(Fields.heading("Properties"));
    nodes.add(properties(unit));
    nodes.add(Fields.heading("Protection"));
    nodes.add(Fields.labelled("Weak to, besides what the properties bring", weaknesses(unit)));
    nodes.add(Fields.labelled("Damage taken off, by element", resistances(unit)));
    nodes.add(Fields.labelled("Chance to block a status, %", statusResistances(unit)));
    if (hero) {
      nodes.add(Fields.heading("Wears when the game starts"));
      nodes.add(equipment(unit));
    } else {
      nodes.add(Fields.heading("Loot"));
      nodes.add(Fields.labelled("Can be stolen", carries(unit)));
      nodes.add(Fields.labelled("May be left behind after the battle", drops(unit)));
    }
    return nodes;
  }

  @Override
  protected void edit(String field, UnaryOperator<UnitDefinition> change) {
    super.edit(field, change);
    if (preview != null) {
      preview.show(entry());
    }
  }

  private Node basics(UnitDefinition unit) {
    FlowPane basics =
        new FlowPane(
            14,
            12,
            Fields.labelled(
                "Name",
                Fields.text(
                    "name",
                    unit.name(),
                    name -> edit("name", u -> u.toBuilder().name(name).build()))));
    if (hero) {
      basics
          .getChildren()
          .addAll(
              Fields.labelled(
                  "Refills RP by",
                  Fields.choice(
                      "source",
                      List.of(ResourceSource.values()),
                      unit.resourceSource(),
                      Labels::of,
                      source ->
                          edit("source", u -> u.toBuilder().resourceSource(source).build()))),
              Fields.labelled(
                  "In battle",
                  Fields.check(
                      "steals",
                      "Can steal",
                      unit.canSteal(),
                      on -> edit("steals", u -> u.toBuilder().canSteal(on).build()))));
    } else {
      basics
          .getChildren()
          .addAll(
              number("XP", "experience", unit.experience(), UnitDefinitionBuilder::experience),
              number("Money", "money", unit.money(), UnitDefinitionBuilder::money),
              number(
                  "RP for slaying heroes",
                  "slay-reward",
                  unit.slayReward(),
                  UnitDefinitionBuilder::slayReward));
    }
    return basics;
  }

  private Node growth(Growth growth) {
    GridPane grid = new GridPane();
    grid.getStyleClass().add("level-grid");
    grid.addRow(
        0,
        new Label(),
        Fields.muted("Level 1"),
        Fields.muted("Level " + game().levelCap()),
        Fields.muted("Curve"),
        Fields.muted("Curve: 100 grows evenly, less grows late, more grows early; 0 to 200"));
    curve(grid, 1, "strength", growth.strength(), g -> g::strength, Growth::strength);
    curve(
        grid, 2, "intelligence", growth.intelligence(), g -> g::intelligence, Growth::intelligence);
    curve(grid, 3, "vitality", growth.vitality(), g -> g::vitality, Growth::vitality);
    curve(grid, 4, "speed", growth.speed(), g -> g::speed, Growth::speed);
    StatCurve health = growth.health() == null ? NO_HEALTH : growth.health();
    curve(
        grid,
        5,
        "extra HP",
        health,
        g -> g::health,
        g -> g.health() == null ? NO_HEALTH : g.health());
    return grid;
  }

  private void curve(
      GridPane grid,
      int row,
      String stat,
      StatCurve curve,
      Function<Growth.GrowthBuilder, Function<StatCurve, Growth.GrowthBuilder>> setter,
      Function<Growth, StatCurve> getter) {
    String id = stat.replace(' ', '-');
    Edits<StatCurve> edits =
        (field, change) ->
            edit(
                field,
                u -> {
                  Growth now = u.growth();
                  StatCurve changed = change.apply(getter.apply(now));
                  return u.toBuilder()
                      .growth(setter.apply(now.toBuilder()).apply(changed).build())
                      .build();
                });
    grid.addRow(
        row,
        new Label(Character.toUpperCase(stat.charAt(0)) + stat.substring(1)),
        Fields.number(
            id + "-start",
            curve.start(),
            value -> edits.apply(id + "-start", c -> c.toBuilder().start(value).build())),
        Fields.number(
            id + "-target",
            curve.target(),
            value -> edits.apply(id + "-target", c -> c.toBuilder().target(value).build())),
        Fields.number(
            id + "-curve",
            curve.curve(),
            value -> edits.apply(id + "-curve", c -> c.toBuilder().curve(value).build())));
  }

  private Node fighting(UnitDefinition unit) {
    return new FlowPane(
        14,
        12,
        number("Weapon power", "weapon", unit.weaponPower(), UnitDefinitionBuilder::weaponPower),
        number("Armor", "armor", unit.armor(), UnitDefinitionBuilder::armor),
        number("Range", "range", unit.attackRange(), UnitDefinitionBuilder::attackRange),
        number("Accuracy, %", "accuracy", unit.accuracy(), UnitDefinitionBuilder::accuracy),
        number("Evasion, %", "evasion", unit.evasion(), UnitDefinitionBuilder::evasion),
        number("Critical, %", "crit", unit.critChance(), UnitDefinitionBuilder::critChance),
        number(
            "Regains HP each turn, %",
            "regen",
            unit.regenPercent(),
            UnitDefinitionBuilder::regenPercent),
        number(
            "Tramples those around, %",
            "trample",
            unit.tramplePercent(),
            UnitDefinitionBuilder::tramplePercent),
        number(
            "Critical damage, +%", "crit-bonus", unit.critBonus(), UnitDefinitionBuilder::critBonus));
  }

  private Node onHit(UnitDefinition unit) {
    LevelGrid grid = new LevelGrid(1);
    grid.abilities(
        "on-hit",
        unit.onHit(),
        AbilityPlace.ON_HIT,
        game(),
        (id, change) -> edit(id, u -> u.toBuilder().onHit(change.apply(u.onHit())).build()),
        (id, change) ->
            restructure(id, u -> u.toBuilder().onHit(change.apply(u.onHit())).build()));
    return grid;
  }

  private Node spells(UnitDefinition unit) {
    List<Choice> all = Choice.spells(game());
    Edits<List<KnownSkill>> restructures =
        (id, change) ->
            restructure(id, u -> u.toBuilder().skills(change.apply(u.skills())).build());
    RowGrid rows =
        RowGrid.of(
            "spell",
            unit.skills(),
            (field, known, edits) -> spell(field, known, all, edits),
            (id, change) -> edit(id, u -> u.toBuilder().skills(change.apply(u.skills())).build()),
            restructures);
    Set<String> has = new HashSet<>(unit.skills().stream().map(KnownSkill::skill).toList());
    return new VBox(
        10,
        rows,
        menu(
            "spell-add",
            "Add spell",
            all.stream().filter(choice -> !has.contains(choice.id())).toList(),
            id -> KnownSkill.builder().skill(id).level(hero ? 0 : 1).build(),
            restructures));
  }

  private List<Node> spell(
      String field, KnownSkill known, List<Choice> all, Edits<KnownSkill> edits) {
    Choice spell = Choice.find(all, known.skill());
    SkillDefinition definition = game().skillsById().get(known.skill());
    int most = Math.max(definition == null ? 1 : definition.levels(), known.level());
    String id = field + "-level";
    Label name = new Label(spell == null ? known.skill() : spell.label());
    Node level =
        Fields.choice(
            id,
            IntStream.rangeClosed(0, most).boxed().toList(),
            known.level(),
            number -> "Level " + number,
            number -> edits.apply(id, now -> now.toBuilder().level(number).build()));
    String from = field + "-from";
    return List.of(
        name,
        level,
        new Label(hero ? "learned from hero level" : "used from monster level"),
        Fields.number(
            from,
            known.fromLevel(),
            number -> edits.apply(from, now -> now.toBuilder().fromLevel(number).build())));
  }

  /** What the hero starts with in each place, out of all that fits there. */
  private Node equipment(UnitDefinition unit) {
    FlowPane places = new FlowPane(14, 12);
    for (EquipmentSlot slot : EquipmentSlot.values()) {
      List<Choice> fitting =
          Choice.withNone(
              Choice.items(
                  game().items().stream()
                      .filter(item -> item.fits(slot) && item.fits(unit.id()))
                      .toList()));
      String field = "wears-" + slot;
      Choice worn = Choice.find(fitting, unit.equipment().getOrDefault(slot, Choice.NONE.id()));
      places
          .getChildren()
          .add(
              Fields.labelled(
                  Labels.of(slot),
                  Fields.choice(
                      field,
                      fitting,
                      worn,
                      Choice::label,
                      item -> edit(field, u -> wearing(u, slot, item)))));
    }
    return places;
  }

  private Node properties(UnitDefinition unit) {
    VBox boxes = new VBox(8);
    Stream.of(Property.values())
        .filter(property -> hero || property != Property.HERO)
        .forEach(
            property -> {
              String field = "is-" + property;
              boxes
                  .getChildren()
                  .add(
                      Fields.check(
                          field,
                          property.getLabel() + ": " + describe(property),
                          unit.is(property),
                          on ->
                              edit(
                                  field,
                                  u ->
                                      u.toBuilder()
                                          .properties(toggled(u.properties(), property, on))
                                          .build())));
            });
    return boxes;
  }

  private Node weaknesses(UnitDefinition unit) {
    FlowPane boxes = new FlowPane(14, 8);
    for (Element element : Element.values()) {
      if (Element.WEAKNESSES.contains(element)) {
        String field = "weak-" + element;
        boxes
            .getChildren()
            .add(
                Fields.check(
                    field,
                    Labels.of(element),
                    unit.weaknesses().contains(element),
                    on ->
                        edit(
                            field,
                            u ->
                                u.toBuilder()
                                    .weaknesses(toggled(u.weaknesses(), element, on))
                                    .build())));
      }
    }
    boxes
        .getChildren()
        .add(
            Fields.check(
                "deathless",
                "Can't be killed at once",
                unit.deathless(),
                on -> edit("deathless", u -> u.toBuilder().deathless(on).build())));
    return boxes;
  }

  private Node resistances(UnitDefinition unit) {
    FlowPane fields = new FlowPane(14, 12);
    Stream.of(Element.values())
        .filter(element -> element != Element.LIFE)
        .forEach(
            element ->
                fields
                    .getChildren()
                    .add(
                        amount(
                            Labels.of(element),
                            "resist-" + element,
                            unit.resistances().getOrDefault(element, 0),
                            (u, value) ->
                                u.toBuilder()
                                    .resistances(with(u.resistances(), element, value))
                                    .build())));
    return fields;
  }

  private Node statusResistances(UnitDefinition unit) {
    FlowPane fields = new FlowPane(14, 12);
    for (Choice status : Choice.statuses(game())) {
      fields
          .getChildren()
          .add(
              amount(
                  status.label(),
                  "block-" + status.id(),
                  unit.statusResistances().getOrDefault(status.id(), 0),
                  (u, value) ->
                      u.toBuilder()
                          .statusResistances(with(u.statusResistances(), status.id(), value))
                          .build()));
    }
    return fields;
  }

  private Node carries(UnitDefinition unit) {
    List<Choice> items = Choice.withNone(Choice.items(game()));
    Loot loot = unit.carries();
    FlowPane fields =
        new FlowPane(
            10,
            10,
            Fields.choice(
                "carries",
                items,
                Choice.find(items, loot == null ? "" : loot.item()),
                Choice::label,
                choice ->
                    restructure(
                        "carries", u -> u.toBuilder().carries(carried(u, choice)).build())));
    if (loot != null) {
      fields
          .getChildren()
          .addAll(
              Fields.number(
                  "carries-chance",
                  loot.chance(),
                  chance ->
                      edit(
                          "carries-chance",
                          u -> u.toBuilder().carries(withChance(u.carries(), chance)).build())),
              new Label("% from the front"));
    }
    return fields;
  }

  private Node drops(UnitDefinition unit) {
    List<Choice> items = Choice.items(game());
    Edits<List<Loot>> restructures =
        (id, change) -> restructure(id, u -> u.toBuilder().drops(change.apply(u.drops())).build());
    RowGrid rows =
        RowGrid.of(
            "drop",
            unit.drops(),
            (field, loot, edits) -> drop(field, loot, items, edits),
            (id, change) -> edit(id, u -> u.toBuilder().drops(change.apply(u.drops())).build()),
            restructures);
    return new VBox(
        10,
        rows,
        menu(
            "drop-add",
            "Add item",
            items,
            id -> Loot.builder().item(id).chance(NEW_CHANCE).build(),
            restructures));
  }

  private static List<Node> drop(
      String field, Loot loot, List<Choice> items, Edits<Loot> edits) {
    Choice item = Choice.find(items, loot.item());
    String id = field + "-chance";
    return List.of(
        new Label(item == null ? loot.item() : item.label()),
        Fields.number(
            id, loot.chance(), chance -> edits.apply(id, now -> withChance(now, chance))),
        new Label("%"));
  }

  private Node number(
      String label,
      String field,
      int value,
      BiFunction<UnitDefinitionBuilder, Integer, UnitDefinitionBuilder> setter) {
    return amount(
        label, field, value, (unit, number) -> setter.apply(unit.toBuilder(), number).build());
  }

  private Node amount(
      String label,
      String field,
      int value,
      BiFunction<UnitDefinition, Integer, UnitDefinition> change) {
    return Fields.labelled(
        label,
        Fields.number(field, value, number -> edit(field, unit -> change.apply(unit, number))));
  }

  private static <R> MenuButton menu(
      String id,
      String text,
      List<Choice> choices,
      Function<String, R> create,
      Edits<List<R>> restructures) {
    MenuButton menu = new MenuButton(text);
    menu.setId(id);
    menu.setDisable(choices.isEmpty());
    for (Choice choice : choices) {
      MenuItem item = new MenuItem(choice.label());
      item.setOnAction(
          _ -> restructures.apply(id, all -> Lists.with(all, create.apply(choice.id()))));
      menu.getItems().add(item);
    }
    return menu;
  }

  private static Loot carried(UnitDefinition unit, Choice item) {
    if (item.equals(Choice.NONE)) {
      return null;
    }
    int chance = unit.carries() == null ? NEW_CHANCE : unit.carries().chance();
    return Loot.builder().item(item.id()).chance(chance).build();
  }

  private static Loot withChance(Loot loot, int chance) {
    return Loot.builder().item(loot.item()).chance(chance).build();
  }

  private static UnitDefinition wearing(UnitDefinition unit, EquipmentSlot slot, Choice item) {
    Map<EquipmentSlot, String> equipment = new HashMap<>(unit.equipment());
    if (item == Choice.NONE) {
      equipment.remove(slot);
    } else {
      equipment.put(slot, item.id());
    }
    return unit.toBuilder().equipment(equipment).build();
  }

  private static String describe(Property property) {
    return switch (property) {
      case UNDEAD -> "weak to Fire, healing spells hurt it";
      case REGEN -> "weak to Fire; set how much it regains under Fighting";
      case STEEL -> "weak to Thunder";
      case FIERY -> "weak to Ice";
      case BLANK -> "Life spells do nothing to it, and there is nothing to drain";
      case HERO -> "spells do 10% less damage, except Life";
    };
  }

  private static <E> Set<E> toggled(Set<E> all, E one, boolean on) {
    Set<E> changed = new HashSet<>(all);
    if (on) {
      changed.add(one);
    } else {
      changed.remove(one);
    }
    return changed;
  }

  /** Zero is the same as having no entry. */
  private static <K> Map<K, Integer> with(Map<K, Integer> amounts, K key, int amount) {
    Map<K, Integer> changed = new HashMap<>(amounts);
    if (amount == 0) {
      changed.remove(key);
    } else {
      changed.put(key, amount);
    }
    return changed;
  }
}
