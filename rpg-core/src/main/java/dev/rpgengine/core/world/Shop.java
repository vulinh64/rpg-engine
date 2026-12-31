package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.ItemDefinition;
import java.util.List;

/** Buying from one shop's stock, and selling anything that has a price. */
public final class Shop {

  /** The part of the price a shop pays, in percent. */
  private static final int RESALE_PERCENT = 50;

  private final PartyBag bag;
  private final GameState state;
  private final List<ItemDefinition> stock;

  Shop(GameContent content, GameState state, List<String> stock) {
    this.bag = new PartyBag(content, state);
    this.state = state;
    this.stock = stock.stream().map(content.itemsById()::get).toList();
  }

  public static int resalePrice(ItemDefinition item) {
    return item.price() * RESALE_PERCENT / 100;
  }

  /** What it sells now. Gear for heroes of a higher level only appears once somebody needs it. */
  public List<ItemDefinition> stock() {
    return stock.stream()
        .filter(
            item ->
                item.level() == 0
                    || state.getParty().stream()
                        .anyMatch(member -> member.canWear(item, item.slot())))
        .toList();
  }

  /** What the party carries and could sell. Worn equipment has to be taken off first. */
  public List<ItemDefinition> sellable() {
    return bag.items().stream().filter(item -> resalePrice(item) > 0).toList();
  }

  public boolean canBuy(ItemDefinition item) {
    return stock().contains(item) && state.getMoney() >= item.price();
  }

  public void buy(ItemDefinition item) {
    if (!canBuy(item)) {
      throw new IllegalArgumentException("Can't buy " + item.id());
    }
    state.addMoney(-item.price());
    state.getInventory().add(item.id(), 1);
  }

  public void sell(ItemDefinition item) {
    if (!sellable().contains(item)) {
      throw new IllegalArgumentException("Can't sell " + item.id());
    }
    state.getInventory().removeOne(item.id());
    state.addMoney(resalePrice(item));
  }
}
