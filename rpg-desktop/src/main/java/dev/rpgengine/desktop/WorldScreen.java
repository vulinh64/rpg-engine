package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.ScriptRunner;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.GameState;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.PartyMember;
import dev.rpgengine.core.world.World;
import java.util.Optional;

/** Walking around and talking. */
final class WorldScreen extends ScreenAdapter {

  private static final float STEP_SECONDS = 0.14f;
  private static final int STATUS_WIDTH = 170;
  private static final float NOTICE_SECONDS = 2;

  private final RpgGame game;
  private final World world;
  private final Canvas canvas;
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
    this.notice = notice;
    this.world = game.getWorld();
    this.canvas = game.getCanvas();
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
    if (Keys.save()) {
      notice = game.save();
      noticeLeft = NOTICE_SECONDS;
      return;
    }
    if (Keys.load()) {
      game.load();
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
        case null -> script = null;
        case Command.Warp warp -> {
          world.warp(warp.map(), warp.pos());
          arrive();
        }
        case Command.Shop shop -> {
          prompt = shop;
          game.openShop(shop.stock(), this);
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
      view.tag(npc.name(), npc.pos().x(), npc.pos().y(), Color.WHITE);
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
    } else if (prompt instanceof Command.Choice choice) {
      canvas.dialogue(null, choice.text());
      canvas.menu(
          choice.options().stream().map(Command.Option::text).toList(),
          option,
          20,
          Canvas.HEIGHT - 110);
    }
    canvas.end();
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
}
