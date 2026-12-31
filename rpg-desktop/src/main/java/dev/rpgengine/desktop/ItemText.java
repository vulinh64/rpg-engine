package dev.rpgengine.desktop;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import java.util.ArrayList;
import java.util.List;

/** Says what items do. */
final class ItemText {

  private final GameContent content;
  private final SkillText skillText;

  ItemText(GameContent content) {
    this.content = content;
    this.skillText = new SkillText(content);
  }

  static String slot(EquipmentSlot slot) {
    return switch (slot) {
      case WEAPON -> "Weapon";
      case HEAD -> "Head";
      case BODY -> "Body";
      case BOOTS -> "Boots";
    };
  }

  String money(int amount) {
    return amount + " " + content.currency();
  }

  /** Who can wear the item; empty for what nobody wears. */
  String wearers(ItemDefinition item) {
    if (item.kind() != ItemKind.EQUIPMENT) {
      return "";
    }
    String slot = slot(item.slot());
    return item.users().isEmpty()
        ? slot + " for everyone"
        : slot
            + " for "
            + String.join(
                ", ", item.users().stream().map(id -> content.unit(id).name()).toList());
  }

  String describe(ItemDefinition item) {
    return switch (item.kind()) {
      case CONSUMABLE -> consumable(item);
      case BATTLE ->
          item.cast()
              .map(cast -> content.skillsById().get(cast.skill()).at(cast.level()))
              .map(skill -> "In battle: %s (%s)".formatted(skill.name(), skillText.effects(skill)))
              .orElse("");
      case BOOST -> "For good: " + skillText.bonus(item.bonus());
      case EQUIPMENT ->
          item.onHit().isEmpty()
              ? skillText.bonus(item.bonus())
              : skillText.bonus(item.bonus()) + ".  Hits: " + skillText.onHit(item.onHit());
    };
  }

  private String consumable(ItemDefinition item) {
    List<String> parts = new ArrayList<>();
    if (item.heal() > 0) {
      parts.add("Heals " + item.heal());
    }
    if (item.restore() > 0) {
      parts.add("Restores " + item.restore() + " RP");
    }
    if (!item.cures().isEmpty()) {
      parts.add("Cures " + String.join(", ", item.cures().stream().map(this::status).toList()));
    }
    return String.join(", ", parts);
  }

  private String status(String id) {
    return content.statusesById().get(id).name();
  }
}
