package dev.rpgengine.desktop;

import com.badlogic.gdx.Screen;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.world.PartyBag;
import dev.rpgengine.core.world.Shop;
import java.util.List;

/** Buying and selling. Leaving goes back to the screen that opened the shop. */
final class ShopScreen extends ScreenAdapter {

  private static final int LEFT = 40;
  private static final int RIGHT_EDGE = 600;
  private static final int FIRST_ROW = 80;
  private static final int ROW = 20;
  private static final int VISIBLE = 13;

  private final RpgGame game;
  private final Screen back;
  private final Canvas canvas;
  private final Shop shop;
  private final PartyBag bag;
  private final ItemText text;
  private boolean selling;
  private int index;

  ShopScreen(RpgGame game, List<String> stock, Screen back) {
    this.game = game;
    this.back = back;
    this.canvas = game.getCanvas();
    this.shop = game.getWorld().shop(stock);
    this.bag = game.getWorld().bag();
    this.text = new ItemText(game.getWorld().getContent());
  }

  @Override
  public void render(float delta) {
    if (Keys.cancel()) {
      game.setScreen(back);
      return;
    }
    update();
    draw();
  }

  private void update() {
    if (Keys.sideways() != 0) {
      selling = !selling;
      index = 0;
    }
    List<ItemDefinition> items = items();
    if (items.isEmpty()) {
      return;
    }
    index = Keys.select(index, items.size());
    if (Keys.confirm()) {
      trade(items.get(index));
    }
  }

  private void trade(ItemDefinition item) {
    if (selling) {
      shop.sell(item);
      // The last one of its kind takes its line with it.
      index = Math.clamp(index, 0, Math.max(0, items().size() - 1));
    } else if (shop.canBuy(item)) {
      shop.buy(item);
    }
  }

  private List<ItemDefinition> items() {
    return selling ? shop.sellable() : shop.stock();
  }

  private void draw() {
    canvas.begin();
    canvas.panel(20, 20, Canvas.WIDTH - 40f, Canvas.HEIGHT - 40f);
    canvas.text("Buy", LEFT, 36, selling ? Color.GRAY : Color.GOLD);
    canvas.text("Sell", LEFT + 60f, 36, selling ? Color.GOLD : Color.GRAY);
    canvas.right(text.money(game.getWorld().getState().getMoney()), RIGHT_EDGE, 36, Color.WHITE);
    List<ItemDefinition> items = items();
    if (items.isEmpty()) {
      canvas.text("Nothing to sell", LEFT, FIRST_ROW, Color.GRAY);
    } else {
      drawItems(items);
      drawDetails(items.get(index));
    }
    canvas.text(
        "Left and right switch, Enter trades one, Escape leaves",
        LEFT,
        Canvas.HEIGHT - 46f,
        Color.GRAY);
    canvas.end();
  }

  private void drawItems(List<ItemDefinition> items) {
    int first = Math.max(0, index - VISIBLE + 1);
    for (int i = first; i < Math.min(items.size(), first + VISIBLE); i++) {
      ItemDefinition item = items.get(i);
      float y = FIRST_ROW + (i - first) * (float) ROW;
      Color usual = selling || shop.canBuy(item) ? Color.WHITE : Color.GRAY;
      Color color = i == index ? Color.GOLD : usual;
      canvas.text(item.name(), LEFT, y, color);
      canvas.text("have " + bag.count(item), 330, y, color);
      int price = selling ? Shop.resalePrice(item) : item.price();
      canvas.right(text.money(price), RIGHT_EDGE, y, color);
    }
  }

  private void drawDetails(ItemDefinition item) {
    canvas.text(text.describe(item), LEFT, 360, Color.GOLD);
    canvas.text(text.wearers(item), LEFT, 380, Color.LIGHT_GRAY);
    if (!selling && !shop.canBuy(item)) {
      canvas.text("You can't afford this", LEFT, 400, Color.SALMON);
    }
  }
}
