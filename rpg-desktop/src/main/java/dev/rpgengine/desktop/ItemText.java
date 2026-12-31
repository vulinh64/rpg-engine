package dev.rpgengine.desktop;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.StatusDefinition;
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
      case OFF_HAND -> "Other hand";
      case HEAD -> "Head";
      case BODY -> "Body";
      case BOOTS -> "Boots";
    };
  }

  /** How a weapon can be held, if there is anything special about it. */
  static String hands(ItemDefinition item) {
    if (item.twoHanded()) {
      return "+50% damage if the other hand is empty";
    }
    return item.eitherHand() ? "Fits both hands: 75% and 50% damage" : "";
  }

  String money(int amount) {
    return "%,d %s".formatted(amount, content.currency());
  }

  /** Who can wear the item; empty for what nobody wears. */
  String wearers(ItemDefinition item) {
    if (item.kind() != ItemKind.EQUIPMENT) {
      return "";
    }
    String slot = slot(item.slot());
    String level = item.level() > 1 ? ", from level " + item.level() : "";
    String hands = hands(item);
    return (item.users().isEmpty()
        ? slot + " for everyone"
        : slot
            + " for "
            + String.join(
                ", ", item.users().stream().map(id -> content.unit(id).name()).toList()))
        + level
        + (hands.isEmpty() ? "" : ". " + hands);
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
      parts.add(heal(item));
    }
    if (item.restore() > 0) {
      parts.add("Restores " + item.restore() + " RP");
    }
    if (!item.cures().isEmpty()) {
      parts.add("Cures " + String.join(", ", item.cures().stream().map(this::status).toList()));
    }
    if (item.cleanses()) {
      parts.add("Cures all ailments");
    }
    for (String id : item.effects()) {
      StatusDefinition effect = content.statusesById().get(id);
      parts.add("%s for %d turns".formatted(skillText.bonus(effect.bonus()), effect.turns()));
    }
    return String.join(", ", parts);
  }

  static String heal(ItemDefinition item) {
    if (item.heal() >= Stats.MAX_HEALTH) {
      return "Heals fully";
    }
    return "Heals " + range(item.heal(), item.healExtra());
  }

  /** As in "20-40", or a single number if nothing is left to chance. */
  static String range(int least, int extra) {
    return extra == 0 ? String.valueOf(least) : least + "-" + (least + extra);
  }

  private String status(String id) {
    return content.statusesById().get(id).name();
  }
}
