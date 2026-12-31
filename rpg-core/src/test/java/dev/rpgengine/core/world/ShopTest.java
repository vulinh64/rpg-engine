package dev.rpgengine.core.world;

import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.save.SaveException;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.ScriptRunner;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShopTest {

  private static final ItemDefinition POTION = item("potion", 15);
  private static final ItemDefinition RELIC = item("relic", 0);
  private static final GameContent CONTENT =
      Fixtures.content(List.of("...."), List.of(), List.of()).toBuilder()
          .items(List.of(POTION, RELIC))
          .build();

  @Test
  void buyingTakesMoneyUntilItRunsOut() {
    World world = worldWith(40);
    Shop shop = world.shop(List.of("potion"));

    shop.buy(POTION);
    shop.buy(POTION);

    assertEquals(10, world.getState().getMoney());
    assertEquals(2, world.bag().count(POTION));
    assertFalse(shop.canBuy(POTION));
    assertThrows(IllegalArgumentException.class, () -> shop.buy(POTION));
  }

  @Test
  void sellingPaysHalfAndRefusesWhatHasNoPrice() {
    World world = worldWith(0);
    world.getState().getInventory().add("potion", 1);
    world.getState().getInventory().add("relic", 1);
    Shop shop = world.shop(List.of());

    assertEquals(List.of(POTION), shop.sellable());
    shop.sell(POTION);

    assertEquals(7, world.getState().getMoney());
    assertThrows(IllegalArgumentException.class, () -> shop.sell(POTION));
    assertThrows(IllegalArgumentException.class, () -> shop.sell(RELIC));
  }

  @Test
  void onlyTheStockIsForSale() {
    Shop shop = worldWith(100).shop(List.of());

    assertFalse(shop.canBuy(POTION));
  }

  @Test
  void moneyIsSavedButNeverReachesANewGame() throws SaveException {
    World world = worldWith(123);

    assertEquals(
        123, World.restore(CONTENT, world.save(), UNLUCKY).getState().getMoney());
    assertEquals(0, World.newGame(CONTENT, UNLUCKY).getState().getMoney());
  }

  @Test
  void moneyStaysWithinItsLimits() {
    GameState state = worldWith(5).getState();

    state.addMoney(-50);
    assertEquals(0, state.getMoney());
    state.addMoney(Integer.MAX_VALUE);
    state.addMoney(Integer.MAX_VALUE);
    assertTrue(state.getMoney() > 0);
  }

  @Test
  void aScriptGoesOnAfterTheShop() {
    ScriptRunner script =
        new ScriptRunner(
            List.of(
                Command.Shop.builder().stock(List.of("potion")).build(),
                Command.Say.builder().text("Bye").build()),
            worldWith(0).getState());

    assertInstanceOf(Command.Shop.class, script.next().orElseThrow());
    assertInstanceOf(Command.Say.class, script.next().orElseThrow());
  }

  private static World worldWith(int money) {
    World world = World.newGame(CONTENT, UNLUCKY);
    world.getState().addMoney(money);
    return world;
  }

  private static ItemDefinition item(String id, int price) {
    return ItemDefinition.builder()
        .id(id)
        .name(id)
        .kind(ItemKind.CONSUMABLE)
        .abilities(List.of(new Ability.Heal(List.of(5))))
        .price(price)
        .build();
  }
}
