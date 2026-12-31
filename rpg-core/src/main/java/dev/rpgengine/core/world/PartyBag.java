package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.Inventory;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.rules.Stats;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/** Using and wearing the party's items between battles. */
@RequiredArgsConstructor
public final class PartyBag {

  private final GameContent content;
  private final GameState state;

  /** What the party carries, in the order of the game data. Worn equipment is not included. */
  public List<ItemDefinition> items() {
    return content.items().stream().filter(item -> count(item) > 0).toList();
  }

  public int count(ItemDefinition item) {
    return inventory().count(item.id());
  }

  /** Whether using the item on the hero now would do anything. */
  public boolean canUse(ItemDefinition item, PartyMember member) {
    Stats stats = member.stats();
    return count(item) > 0
        && switch (item.kind()) {
          case CONSUMABLE ->
              (item.heal() > 0 && member.getHealth() < stats.maxHealth())
                  || (item.restore() > 0 && member.getResource() < stats.maxResource());
          case BOOST -> true;
          case BATTLE, EQUIPMENT -> false;
        };
  }

  public void use(ItemDefinition item, PartyMember member) {
    if (!canUse(item, member)) {
      throw new IllegalArgumentException(item.id() + " is of no use now");
    }
    inventory().removeOne(item.id());
    switch (item.kind()) {
      case CONSUMABLE ->
          member.recover(
              member.getHealth() + item.heal(), member.getResource() + item.restore());
      case BOOST -> member.boost(item.bonus());
      case BATTLE, EQUIPMENT -> throw new IllegalStateException("Already refused");
    }
  }

  /** What the hero could put on instead of what it wears there now. */
  public List<ItemDefinition> fitting(PartyMember member, EquipmentSlot slot) {
    return items().stream()
        .filter(item -> item.slot() == slot && item.fits(member.getDefinition().id()))
        .toList();
  }

  public void equip(ItemDefinition item, PartyMember member) {
    if (count(item) == 0 || !item.fits(member.getDefinition().id())) {
      throw new IllegalArgumentException(
          member.getDefinition().id() + " can't wear " + item.id());
    }
    inventory().removeOne(item.id());
    putBack(member.equip(item));
  }

  public void unequip(PartyMember member, EquipmentSlot slot) {
    putBack(member.unequip(slot));
  }

  private void putBack(Optional<ItemDefinition> item) {
    item.ifPresent(old -> inventory().add(old.id(), 1));
  }

  private Inventory inventory() {
    return state.getInventory();
  }
}
