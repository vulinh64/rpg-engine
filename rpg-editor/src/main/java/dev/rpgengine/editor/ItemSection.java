package dev.rpgengine.editor;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import java.util.List;

final class ItemSection implements Section<ItemDefinition> {

  @Override
  public String noun() {
    return "item";
  }

  @Override
  public List<ItemDefinition> entries(GameContent content) {
    return content.items();
  }

  @Override
  public GameContent with(GameContent content, List<ItemDefinition> entries) {
    return content.toBuilder().items(entries).build();
  }

  @Override
  public String id(ItemDefinition item) {
    return item.id();
  }

  @Override
  public String name(ItemDefinition item) {
    return item.name();
  }

  @Override
  public String summary(ItemDefinition item) {
    return Labels.of(item.slot() == null ? item.kind() : item.slot());
  }

  @Override
  public ItemDefinition create(String id, String name) {
    return ItemDefinition.builder()
        .id(id)
        .name(name)
        .kind(ItemKind.CONSUMABLE)
        .price(10)
        .abilities(List.of(new Ability.Heal(List.of(10))))
        .build();
  }

  @Override
  public ItemDefinition copy(ItemDefinition item, String id, String name) {
    return item.toBuilder().id(id).name(name).build();
  }
}
