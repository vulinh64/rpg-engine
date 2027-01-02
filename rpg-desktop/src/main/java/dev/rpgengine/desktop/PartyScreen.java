package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.world.PartyBag;
import dev.rpgengine.core.world.PartyMember;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** The party's items and equipment. The left side picks what the right side shows. */
final class PartyScreen extends ScreenAdapter {

  private enum Focus {
    /** The list on the left: the items, then each hero. */
    TABS,
    ITEMS,
    /** Which hero gets the chosen item. */
    HERO,
    SLOTS,
    /** What to put into the chosen slot. */
    GEAR
  }

  private static final int LEFT = 20;
  private static final int RIGHT = 200;
  private static final int TOP = 24;
  private static final int HERO_HEIGHT = 58;
  private static final int FIRST_HERO = TOP + 40;
  private static final int VISIBLE = 14;
  private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

  private final RpgGame game;
  private final Canvas canvas;
  private final PartyBag bag;
  private final List<PartyMember> party;
  private final ItemText text;
  private Focus focus = Focus.TABS;
  private int tab;
  private int itemIndex;
  private int heroIndex;
  private int slotIndex;
  private int gearIndex;

  PartyScreen(RpgGame game) {
    this.game = game;
    this.canvas = game.getCanvas();
    this.bag = game.getWorld().bag();
    this.party = game.getWorld().getState().getParty();
    this.text = new ItemText(game.getWorld().getContent());
  }

  @Override
  public void render(float delta) {
    if (Keys.party() || (Keys.cancel() && focus == Focus.TABS)) {
      game.explore();
      return;
    }
    update();
    draw();
  }

  private void update() {
    switch (focus) {
      case TABS -> {
        tab = Keys.select(tab, party.size() + 1);
        if (Keys.confirm()) {
          openTab();
        }
      }
      case ITEMS -> {
        itemIndex = Keys.select(itemIndex, bag.items().size());
        goOn(usable(chosenItem()), Focus.HERO, Focus.TABS);
      }
      case HERO -> {
        heroIndex = Keys.select(heroIndex, party.size());
        if (Keys.cancel()) {
          focus = Focus.ITEMS;
        } else if (Keys.confirm()) {
          useItem();
        }
      }
      case SLOTS -> {
        slotIndex = Keys.select(slotIndex, SLOTS.length);
        gearIndex = 0;
        goOn(!choices().isEmpty(), Focus.GEAR, Focus.TABS);
      }
      case GEAR -> {
        gearIndex = Keys.select(gearIndex, choices().size());
        if (Keys.cancel()) {
          focus = Focus.SLOTS;
        } else if (Keys.confirm()) {
          change();
        }
      }
    }
  }

  private void openTab() {
    if (tab > 0) {
      slotIndex = 0;
      focus = Focus.SLOTS;
    } else if (!bag.items().isEmpty()) {
      itemIndex = 0;
      focus = Focus.ITEMS;
    }
  }

  /** Confirm leads on where that is possible, cancel leads back. */
  private void goOn(boolean possible, Focus next, Focus previous) {
    if (Keys.cancel()) {
      focus = previous;
    } else if (Keys.confirm() && possible) {
      focus = next;
    }
  }

  private void useItem() {
    ItemDefinition item = chosenItem();
    if (!bag.canUse(item, party.get(heroIndex))) {
      return;
    }
    bag.use(item, party.get(heroIndex));
    if (bag.count(item) == 0) {
      itemIndex = 0;
      focus = bag.items().isEmpty() ? Focus.TABS : Focus.ITEMS;
    }
  }

  private void change() {
    choices()
        .get(gearIndex)
        .ifPresentOrElse(
            item -> bag.equip(item, hero(), SLOTS[slotIndex]),
            () -> bag.unequip(hero(), SLOTS[slotIndex]));
    focus = Focus.SLOTS;
  }

  private boolean usable(ItemDefinition item) {
    return party.stream().anyMatch(member -> bag.canUse(item, member));
  }

  private ItemDefinition chosenItem() {
    return bag.items().get(itemIndex);
  }

  private PartyMember hero() {
    return party.get(tab - 1);
  }

  /** Everything that fits the slot; an empty choice takes off what is worn there. */
  private List<Optional<ItemDefinition>> choices() {
    List<Optional<ItemDefinition>> choices =
        new ArrayList<>(
            bag.fitting(hero(), SLOTS[slotIndex]).stream().map(Optional::of).toList());
    if (hero().equipment().containsKey(SLOTS[slotIndex])) {
      choices.add(Optional.empty());
    }
    return choices;
  }

  private void draw() {
    canvas.begin();
    canvas.panel(6, 6, 180, Canvas.HEIGHT - 12f);
    canvas.panel(190, 6, Canvas.WIDTH - 196f, Canvas.HEIGHT - 12f);
    canvas.text("Items", LEFT, TOP, color(tab == 0, focus == Focus.TABS));
    for (int i = 0; i < party.size(); i++) {
      drawHero(i);
    }
    String money = text.money(game.getWorld().getState().getMoney());
    canvas.text(money, LEFT, Canvas.HEIGHT - 30f, Color.WHITE);
    if (tab == 0) {
      drawItems();
    } else {
      drawEquipment();
    }
    canvas.text("Enter chooses, Escape goes back", RIGHT, Canvas.HEIGHT - 30f, Color.GRAY);
    canvas.end();
  }

  private void drawHero(int index) {
    PartyMember member = party.get(index);
    boolean targeting = focus == Focus.HERO;
    boolean chosen = targeting ? index == heroIndex : index == tab - 1;
    int y = FIRST_HERO + index * HERO_HEIGHT;
    String name = member.getDefinition().name() + "  L" + member.getLevel();
    canvas.text(name, LEFT, y, color(chosen, targeting || focus == Focus.TABS));
    canvas.bar(LEFT, y + 18f, 150, member.getHealth(), member.stats().maxHealth(), Color.SCARLET);
    canvas.bar(LEFT, y + 26f, 150, member.getResource(), member.stats().maxResource(), Color.SKY);
  }

  private void drawItems() {
    List<ItemDefinition> items = bag.items();
    if (items.isEmpty()) {
      canvas.text("Nothing yet", RIGHT, TOP, Color.GRAY);
      return;
    }
    int first = Math.max(0, itemIndex - VISIBLE + 1);
    for (int i = first; i < Math.min(items.size(), first + VISIBLE); i++) {
      ItemDefinition item = items.get(i);
      float y = TOP + (i - first) * 20f;
      Color color = focus == Focus.TABS ? Color.LIGHT_GRAY : color(i == itemIndex, true);
      canvas.text(item.name(), RIGHT, y, color);
      canvas.text("x" + bag.count(item), 400, y, color);
    }
    if (focus != Focus.TABS) {
      canvas.text(text.describe(chosenItem()), RIGHT, 330, Color.GOLD);
      String hint =
          switch (chosenItem().kind()) {
            case EQUIPMENT -> "Choose a hero on the left to wear this";
            case BATTLE -> "Only works in battle";
            case CONSUMABLE, BOOST -> usable(chosenItem()) ? "Enter to use" : "Nobody needs this now";
          };
      canvas.text(hint, RIGHT, 350, Color.LIGHT_GRAY);
    }
  }

  private void drawEquipment() {
    PartyMember member = hero();
    drawStats(member);
    for (int i = 0; i < SLOTS.length; i++) {
      float y = 126 + i * 21f;
      Color color = focus == Focus.TABS ? Color.LIGHT_GRAY : color(i == slotIndex, true);
      Optional<ItemDefinition> worn = Optional.ofNullable(member.equipment().get(SLOTS[i]));
      canvas.text(ItemText.slot(SLOTS[i]), RIGHT, y, color);
      canvas.text(worn.map(ItemDefinition::name).orElse("-"), 280, y, color);
    }
    if (focus == Focus.SLOTS) {
      Optional<ItemDefinition> worn =
          Optional.ofNullable(member.equipment().get(SLOTS[slotIndex]));
      canvas.text(worn.map(text::describe).orElse(""), RIGHT, 236, Color.GOLD);
      canvas.text(worn.map(ItemText::hands).orElse(""), RIGHT, 256, Color.LIGHT_GRAY);
      if (choices().isEmpty()) {
        canvas.text("Nothing in the bag fits here", RIGHT, 276, Color.GRAY);
      }
    } else if (focus == Focus.GEAR) {
      drawChoices();
    }
  }

  private void drawStats(PartyMember member) {
    Stats stats = member.stats();
    UnitDefinition unit = member.equipped();
    canvas.text(
        "HP %d/%d    RP %d/%d"
            .formatted(
                member.getHealth(), stats.maxHealth(), member.getResource(), stats.maxResource()),
        RIGHT,
        TOP,
        Color.WHITE);
    canvas.text(
        "Attack %s    Defence %d    Move %d"
            .formatted(
                attack(stats, unit), stats.defence() + unit.armor(), stats.move()),
        RIGHT,
        TOP + 22f,
        Color.WHITE);
    canvas.text(
        "Accuracy %d    Evasion %d    Critical %d%%    Block %d%%"
            .formatted(
                unit.accuracy(),
                unit.evasion(),
                unit.during(unit.blows().getFirst()).critChance(),
                unit.block()),
        RIGHT,
        TOP + 44f,
        Color.WHITE);
    canvas.text(
        "Strength %d    Intelligence %d    Vitality %d    Speed %d"
            .formatted(stats.strength(), stats.intelligence(), stats.vitality(), stats.speed()),
        RIGHT,
        TOP + 66f,
        Color.LIGHT_GRAY);
    if (member.getEffect() != null) {
      canvas.text(
          "%s for %d more steps".formatted(member.getEffect().name(), member.getEffectSteps()),
          RIGHT,
          TOP + 84f,
          Color.LIME);
    }
    if (member.isAiling()) {
      String names =
          String.join(", ", member.ailments().stream().map(StatusDefinition::name).toList());
      canvas.text(
          names + " until cured", RIGHT + (member.getEffect() == null ? 0f : 220f), TOP + 84f,
          Color.VIOLET);
    }
  }

  private void drawChoices() {
    List<Optional<ItemDefinition>> choices = choices();
    for (int i = 0; i < choices.size(); i++) {
      canvas.text(
          choices.get(i).map(ItemDefinition::name).orElse("Take off"),
          RIGHT + 20f,
          246 + i * 20f,
          color(i == gearIndex, true));
    }
    canvas.text(choices.get(gearIndex).map(text::describe).orElse(""), RIGHT, 420, Color.GOLD);
  }

  private static Color color(boolean chosen, boolean focused) {
    if (!chosen) {
      return Color.WHITE;
    }
    return focused ? Color.GOLD : Color.TAN;
  }

  /** The attack of each hand, with its share if that isn't all of it, as in "60 x75% + 58 x50%". */
  private static String attack(Stats stats, UnitDefinition unit) {
    return unit.blows().stream()
        .map(
            blow -> {
              int attack = stats.attack() + unit.during(blow).weaponPower();
              return blow.percent() == 100 ? "" + attack : attack + " x" + blow.percent() + "%";
            })
        .collect(Collectors.joining(" + "));
  }
}
