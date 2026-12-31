package dev.rpgengine.editor;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.AbilityPlace;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.UnitDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import javafx.scene.Node;
import javafx.scene.layout.FlowPane;

final class ItemForm extends EntryForm<ItemDefinition> {

  ItemForm(Supplier<GameContent> content) {
    super(content);
  }

  @Override
  protected List<Node> build(ItemDefinition item) {
    List<Node> nodes = new ArrayList<>();
    nodes.add(Fields.heading(item.id()));
    nodes.add(basics(item));
    if (item.kind() == ItemKind.EQUIPMENT) {
      nodes.add(Fields.labelled("Who can wear it; nobody checked means everyone", users(item)));
    }
    LevelGrid grid = new LevelGrid(1);
    grid.abilities(
        "ability",
        item.abilities(),
        AbilityPlace.of(item.kind()),
        game(),
        (id, change) -> edit(id, i -> withAbilities(i, change.apply(i.abilities()))),
        (id, change) -> restructure(id, i -> withAbilities(i, change.apply(i.abilities()))));
    nodes.add(Fields.labelled("What it does", grid));
    if (item.kind() == ItemKind.EQUIPMENT) {
      LevelGrid onHit = new LevelGrid(1);
      onHit.abilities(
          "on-hit",
          item.onHit(),
          AbilityPlace.ON_HIT,
          game(),
          (id, change) -> edit(id, i -> withOnHit(i, change.apply(i.onHit()))),
          (id, change) -> restructure(id, i -> withOnHit(i, change.apply(i.onHit()))));
      nodes.add(Fields.labelled("What every hit of the wearer does on top", onHit));
    }
    return nodes;
  }

  private Node basics(ItemDefinition item) {
    FlowPane basics =
        new FlowPane(
            14,
            12,
            Fields.labelled(
                "Name",
                Fields.text(
                    "name",
                    item.name(),
                    name -> edit("name", i -> i.toBuilder().name(name).build()))),
            Fields.labelled(
                "Kind",
                Fields.choice(
                    "kind",
                    List.of(ItemKind.values()),
                    item.kind(),
                    Labels::of,
                    kind -> restructure("kind", i -> withKind(i, kind)))),
            Fields.labelled(
                "Price; 0 can't be traded",
                Fields.number(
                    "price",
                    item.price(),
                    price -> edit("price", i -> i.toBuilder().price(price).build()))));
    if (item.kind() == ItemKind.EQUIPMENT) {
      basics
          .getChildren()
          .addAll(
              Fields.labelled(
                  "Slot",
                  Fields.choice(
                      "slot",
                      List.of(EquipmentSlot.values()),
                      item.slot(),
                      Labels::of,
                      slot -> restructure("slot", i -> withSlot(i, slot)))),
              Fields.labelled(
                  "From hero level",
                  Fields.number(
                      "level",
                      item.level(),
                      level -> edit("level", i -> i.toBuilder().level(level).build()))));
    }
    if (item.slot() == EquipmentSlot.WEAPON) {
      basics
          .getChildren()
          .add(
              Fields.labelled(
                  "Hands",
                  new FlowPane(
                      14,
                      8,
                      Fields.check(
                          "two-handed",
                          "150% damage if the other is empty",
                          item.twoHanded(),
                          on -> edit("two-handed", i -> i.toBuilder().twoHanded(on).build())),
                      Fields.check(
                          "either-hand",
                          "Can be the second weapon",
                          item.eitherHand(),
                          on -> edit("either-hand", i -> i.toBuilder().eitherHand(on).build())))));
    }
    return basics;
  }

  private Node users(ItemDefinition item) {
    FlowPane boxes = new FlowPane(14, 8);
    for (UnitDefinition hero : game().heroes()) {
      String id = "user-" + hero.id();
      boxes
          .getChildren()
          .add(
              Fields.check(
                  id,
                  hero.name(),
                  item.users().contains(hero.id()),
                  checked -> edit(id, i -> withUser(i, hero.id(), checked))));
    }
    return boxes;
  }

  private static ItemDefinition withUser(ItemDefinition item, String hero, boolean allowed) {
    List<String> users = new ArrayList<>(item.users());
    users.remove(hero);
    if (allowed) {
      users.add(hero);
    }
    return item.toBuilder().users(users).build();
  }

  private static ItemDefinition withAbilities(ItemDefinition item, List<Ability> abilities) {
    return item.toBuilder().abilities(abilities).build();
  }

  /** Only weapons have anything to do with hands. */
  private static ItemDefinition withSlot(ItemDefinition item, EquipmentSlot slot) {
    boolean weapon = slot == EquipmentSlot.WEAPON;
    return item.toBuilder()
        .slot(slot)
        .twoHanded(weapon && item.twoHanded())
        .eitherHand(weapon && item.eitherHand())
        .build();
  }

  private static ItemDefinition withOnHit(ItemDefinition item, List<Ability> onHit) {
    return item.toBuilder().onHit(onHit).build();
  }

  /** Drops what the new kind has no use for. */
  private static ItemDefinition withKind(ItemDefinition item, ItemKind kind) {
    boolean worn = kind == ItemKind.EQUIPMENT;
    EquipmentSlot slot = item.slot() == null ? EquipmentSlot.WEAPON : item.slot();
    return withSlot(item, worn ? slot : null).toBuilder()
        .kind(kind)
        .level(worn ? item.level() : 0)
        .users(worn ? item.users() : Collections.emptyList())
        .abilities(item.abilities().stream().filter(AbilityPlace.of(kind)::allows).toList())
        .onHit(worn ? item.onHit() : Collections.emptyList())
        .build();
  }
}
