package dev.rpgengine.core.item;

import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * An item. Which fields count depends on the kind.
 *
 * @param price what it costs in a shop; 0 if it can't be traded
 * @param heal health a consumable gives back
 * @param restore resource a consumable gives back
 * @param cures ids of the statuses a consumable ends
 * @param skill id of the skill a battle item sets off
 * @param slot where equipment is worn
 * @param bonus what equipment or a boost adds
 * @param users ids of the heroes who can wear the equipment; empty for everyone
 */
@Builder
public record ItemDefinition(
    String id,
    String name,
    ItemKind kind,
    int price,
    int heal,
    int restore,
    List<String> cures,
    String skill,
    EquipmentSlot slot,
    Bonus bonus,
    List<String> users) {

  public ItemDefinition {
    cures = cures == null ? Collections.emptyList() : List.copyOf(cures);
    bonus = bonus == null ? Bonus.NONE : bonus;
    users = users == null ? Collections.emptyList() : List.copyOf(users);
  }

  public boolean fits(String hero) {
    return kind == ItemKind.EQUIPMENT && (users.isEmpty() || users.contains(hero));
  }
}
