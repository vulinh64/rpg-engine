package dev.rpgengine.desktop;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/** Says what items do. */
@RequiredArgsConstructor
final class ItemText {

  private final GameContent content;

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
          "In battle: " + content.skillsById().get(item.skill()).name();
      case BOOST -> "For good: " + bonus(item.bonus());
      case EQUIPMENT -> bonus(item.bonus());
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

  private String bonus(Bonus bonus) {
    List<String> parts = new ArrayList<>();
    add(parts, "Strength", bonus.strength());
    add(parts, "Spirit", bonus.spirit());
    add(parts, "Vitality", bonus.vitality());
    add(parts, "Speed", bonus.speed());
    add(parts, "HP", bonus.health());
    add(parts, "RP", bonus.resource());
    add(parts, "Attack", bonus.attack());
    add(parts, "Defence", bonus.armor());
    add(parts, "Accuracy", bonus.accuracy());
    add(parts, "Evasion", bonus.evasion());
    add(parts, "Critical", bonus.critChance());
    add(parts, "Critical damage", bonus.critBonus());
    add(parts, "Move", bonus.move());
    add(parts, "Regeneration", bonus.regen());
    addAll(parts, bonus.resistances());
    bonus
        .statusResistances()
        .forEach((status, amount) -> add(parts, "Anti-" + status(status), amount));
    return String.join(", ", parts);
  }

  private String status(String id) {
    return content.statusesById().get(id).name();
  }

  private static void addAll(List<String> parts, Map<String, Integer> resistances) {
    resistances.forEach((element, amount) -> add(parts, "Anti-" + element, amount));
  }

  private static void add(List<String> parts, String name, int amount) {
    if (amount != 0) {
      parts.add("%s %+d".formatted(name, amount));
    }
  }
}
