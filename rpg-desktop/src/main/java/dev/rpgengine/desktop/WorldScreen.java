package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.quest.QuestDefinition;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.script.Charge;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.ScriptRunner;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.GameState;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.PartyMember;
import dev.rpgengine.core.world.World;
import java.util.List;
import java.util.Optional;

/** Walking around and talking. */
final class WorldScreen extends ScreenAdapter {

  private static final float STEP_SECONDS = 0.14f;
  private static final int STATUS_WIDTH = 170;
  private static final float NOTICE_SECONDS = 2;

  private final RpgGame game;
  private final World world;
  private final Canvas canvas;
  private final ItemText text;
  private final QuestText questText;
  private MapView view;

  /** The tile the party is walking away from, and how long the step has taken so far. */
  private GridPos from;
  private float walked = STEP_SECONDS;

  private ScriptRunner script;

  /** Who the running script belongs to. */
  private Npc speaker;

  private Command.Prompt prompt;
  private int option;

  /** A short message to the player, and how much longer it stays. */
  private String notice;

  private float noticeLeft = NOTICE_SECONDS;

  /**
   * @param notice shown for a moment; empty for none
   */
  WorldScreen(RpgGame game, String notice) {
    this.game = game;
    this.world = game.getWorld();
    this.notice = notice.isEmpty() ? game.questNews() : notice;
    this.canvas = game.getCanvas();
    this.text = new ItemText(world.getContent());
    this.questText = new QuestText(world.getContent());
    this.view = new MapView(game, world.map(), 0, 0);
    this.from = world.getState().getPosition();
  }

  @Override
  public void render(float delta) {
    update(delta);
    // The update may have started a battle, which draws itself from the next frame on.
    if (game.getScreen() == this) {
      draw();
    }
  }

  /** Whether nothing happens until the player presses a key. */
  boolean idle() {
    return talking() || walked >= STEP_SECONDS;
  }

  boolean talking() {
    return prompt != null;
  }

  private void update(float delta) {
    noticeLeft -= delta;
    if (prompt != null) {
      updatePrompt();
    } else if (walked < STEP_SECONDS) {
      walked += delta;
    } else {
      updateWalking();
    }
  }

  private void updateWalking() {
    if (world.takeExit()) {
      arrive();
      notice = world.map().name();
      noticeLeft = NOTICE_SECONDS;
      return;
    }
    Optional<EnemyGroup> attacker = world.attacker();
    if (attacker.isPresent()) {
      game.fight(attacker.get());
      return;
    }
    if (Keys.arena()) {
      game.openArena();
      return;
    }
    if (Keys.cancel()) {
      game.openTitle(this);
      return;
    }
    if (Keys.party()) {
      game.openParty();
      return;
    }
    if (Keys.skills()) {
      game.openSkills();
      return;
    }
    if (Keys.quests()) {
      game.openQuests();
      return;
    }
    if (Keys.worldMap()) {
      game.openWorldMap();
      return;
    }
    if (Keys.save()) {
      notice = game.save();
      noticeLeft = NOTICE_SECONDS;
      return;
    }
    if (Keys.load()) {
      game.load(false);
      return;
    }
    if (Keys.confirm()) {
      world
          .facedNpc()
          .ifPresent(
              npc -> {
                speaker = npc;
                script = world.talkTo(npc).orElse(null);
                advance();
              });
      return;
    }
    Keys.directionHeld()
        .ifPresent(
            direction -> {
              GridPos before = world.getState().getPosition();
              if (world.step(direction)) {
                from = before;
                walked = 0;
              }
            });
  }

  private void updatePrompt() {
    if (prompt instanceof Command.Choice choice) {
      option = Keys.select(option, choice.options().size());
      if (Keys.confirm()) {
        script.choose(option);
        advance();
      }
    } else if (prompt instanceof Command.Shop
        || prompt instanceof Command.Colosseum
        || Keys.confirm()) {
      // Back from their screens, the script goes on by itself.
      advance();
    }
  }

  /** Runs the script up to its next prompt, or ends the conversation. */
  private void advance() {
    prompt = null;
    option = 0;
    while (script != null && prompt == null) {
      switch (script.next().orElse(null)) {
        case null -> {
          script = null;
          String news = game.questNews();
          if (!news.isEmpty()) {
            notice = news;
            noticeLeft = NOTICE_SECONDS;
          }
        }
        case Command.Warp warp -> {
          world.warp(warp.map(), warp.pos());
          arrive();
        }
        case Command.Shop shop -> {
          prompt = shop;
          game.openShop(world.getContent().shop(shop.shop()).stock(), this);
        }
        case Command.Colosseum fights -> {
          prompt = fights;
          game.openColosseum(fights, this);
        }
        case Command.Prompt shown -> prompt = shown;
      }
    }
  }

  /** Shows the map the party is on now. */
  private void arrive() {
    view = new MapView(game, world.map(), 0, 0);
    from = world.getState().getPosition();
  }

  private void draw() {
    GameState state = world.getState();
    float progress = Math.min(1, walked / STEP_SECONDS);
    float x = from.x() + (state.getPosition().x() - from.x()) * progress;
    float y = from.y() + (state.getPosition().y() - from.y()) * progress;

    canvas.begin();
    view.lookAt(x, y);
    view.tiles();
    for (Npc npc : world.npcs()) {
      view.figure(
          world.lookOf(npc),
          npc.pos().x(),
          npc.pos().y(),
          facing(npc),
          FigureSheets.STANDING,
          Color.WHITE);
      view.tag(
          npc.name(),
          npc.pos().x(),
          npc.pos().y(),
          state.getQuests().concerns(npc) ? Color.GOLD : Color.WHITE);
    }
    for (EnemyGroup group : world.enemies()) {
      view.figure(
          group.units().getFirst(),
          group.pos().x(),
          group.pos().y(),
          Direction.DOWN,
          FigureSheets.STANDING,
          Color.WHITE);
      view.tag("x" + group.units().size(), group.pos().x(), group.pos().y(), Color.SALMON);
    }
    String leader = state.getParty().getFirst().getDefinition().id();
    view.figure(leader, x, y, state.getFacing(), walkFrame(progress), Color.WHITE);
    drawStatus(state);
    if (noticeLeft > 0 && !notice.isEmpty()) {
      canvas.panel(200, 6, 240, 30);
      canvas.centered(notice, 320, 14, Color.GOLD);
    }
    if (prompt instanceof Command.Say say) {
      canvas.dialogue(say.speaker(), say.text());
    } else if (prompt instanceof Command.QuestDone done) {
      canvas.dialogue("Quest finished: " + done.quest().title(), describe(done));
    } else if (prompt instanceof Command.Choice choice) {
      canvas.dialogue(null, choice.text());
      canvas.menu(
          choice.options().stream().map(Command.Option::text).toList(),
          option,
          20,
          Canvas.HEIGHT - 110);
      if (!choice.bill().isEmpty()) {
        drawBill(choice.bill());
      }
      if (choice.quest() != null) {
        drawQuest(choice.quest());
      }
    }
    canvas.end();
  }

  /** What a night at the inn costs, line by line, and whether the party can pay for it. */
  private void drawBill(List<Charge> bill) {
    float left = 416;
    float right = Canvas.WIDTH - 18f;
    float height = (bill.size() + 3) * 20f + 22;
    float top = Canvas.HEIGHT - 110 - height;
    canvas.panel(left - 12, top, right - left + 24, height);
    canvas.text("Bill", left, top + 9, Color.GOLD);
    float y = top + 29;
    for (Charge charge : bill) {
      Color color = charge.amount() == 0 ? Color.GRAY : Color.WHITE;
      canvas.text(describe(charge), left, y, color);
      if (charge.isFree()) {
        canvas.right("free until L" + charge.freeUntil(), right, y, Color.LIME);
      } else {
        canvas.right("%,d".formatted(charge.amount()), right, y, color);
      }
      y += 20;
    }
    int total = bill.stream().mapToInt(Charge::amount).sum();
    int money = world.getState().getMoney();
    canvas.text("Total", left, y + 4, Color.GOLD);
    canvas.right(text.money(total), right, y + 4, Color.GOLD);
    Color enough = money < total ? Color.SALMON : Color.LIGHT_GRAY;
    canvas.text("You have", left, y + 24, enough);
    canvas.right(text.money(money), right, y + 24, enough);
  }

  private void drawStatus(GameState state) {
    canvas.panel(6, 6, STATUS_WIDTH, state.getParty().size() * 28f + 12);
    float y = 14;
    for (PartyMember member : state.getParty()) {
      boolean drains = member.getDefinition().resourceSource() == ResourceSource.DRAINING;
      Color color = drains ? MapView.DRAINER : MapView.SLAYER;
      if (member.isAiling()) {
        color = Color.VIOLET;
      } else if (member.getEffect() != null) {
        color = Color.LIME;
      }
      canvas.text(
          member.getDefinition().name() + "  L" + member.getLevel(),
          14,
          y,
          color);
      y += 17;
      canvas.bar(14, y, 70, member.getHealth(), member.stats().maxHealth(), Color.SCARLET);
      canvas.bar(92, y, 70, member.getResource(), member.stats().maxResource(), Color.SKY);
      y += 11;
    }
  }

  /** What the party is asked to accept, and what it gets for it. */
  private void drawQuest(QuestDefinition quest) {
    List<String> reward = questText.reward(quest.reward());
    float left = 416;
    float height = (reward.size() + 3) * 20f + 22;
    float top = Canvas.HEIGHT - 110 - height;
    canvas.panel(left - 12, top, Canvas.WIDTH - left + 6, height);
    canvas.text(quest.title(), left, top + 9, Color.GOLD);
    canvas.text(QuestText.kind(quest), left, top + 29, Color.LIGHT_GRAY);
    canvas.text("Reward", left, top + 53, Color.SKY);
    for (int i = 0; i < reward.size(); i++) {
      canvas.text(reward.get(i), left, top + 73 + i * 20, Color.WHITE);
    }
  }

  private String describe(Command.QuestDone done) {
    List<String> reward = questText.reward(done.quest().reward());
    String received = reward.isEmpty() ? "" : "You receive " + String.join(", ", reward) + ".";
    return done.levelUps().isEmpty()
        ? received
        : received + "\nNew level: " + String.join(", ", done.levelUps()) + ".";
  }

  /** Characters turn to the party for as long as they talk with it. */
  private Direction facing(Npc npc) {
    boolean talking = script != null && npc.equals(speaker);
    return talking
        ? Direction.towards(npc.pos(), world.getState().getPosition())
        : Direction.DOWN;
  }

  /** One stride per tile, with the other leg on every second tile. */
  private int walkFrame(float progress) {
    if (progress >= 0.7f) {
      return FigureSheets.STANDING;
    }
    return (from.x() + from.y()) % 2 == 0 ? 1 : 3;
  }

  private static String describe(Charge charge) {
    return switch (charge.kind()) {
      case NIGHT -> "The night";
      case LEVEL -> "Level %d x %d".formatted(charge.count(), charge.each());
      case HEALTH -> missing(charge, "HP");
      case RESOURCE -> missing(charge, "RP");
      case AILMENT -> charge.count() == 0 ? "No ailments" : "Curing ailments";
    };
  }

  private static String missing(Charge charge, String what) {
    String missing = "%,d missing %s".formatted(charge.count(), what);
    return charge.isFree() ? missing : missing + " x " + charge.each();
  }
}
