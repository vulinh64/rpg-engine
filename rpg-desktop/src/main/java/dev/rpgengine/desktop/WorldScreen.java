package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.ScriptRunner;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.Feeding;
import dev.rpgengine.core.world.GameState;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.PartyMember;
import dev.rpgengine.core.world.World;
import java.util.List;

/** Walking around, talking and feeding. */
final class WorldScreen extends ScreenAdapter {

  private static final float STEP_SECONDS = 0.14f;
  private static final float DRAIN_SECONDS = 0.08f;
  private static final int STATUS_WIDTH = 170;
  private static final float NOTICE_SECONDS = 2;

  private final RpgGame game;
  private final World world;
  private final Canvas canvas;
  private MapView view;

  /** The tile the party is walking away from, and how long the step has taken so far. */
  private GridPos from;
  private float walked = STEP_SECONDS;

  private Npc partner;
  private ScriptRunner script;
  private Command.Prompt prompt;
  private int option;
  private Feeding feeding;
  private float drainTime;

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
    this.view = new MapView(canvas, world.map(), 0);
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
    if (feeding != null) {
      updateFeeding(delta);
    } else if (prompt != null) {
      updatePrompt();
    } else if (walked < STEP_SECONDS) {
      walked += delta;
    } else {
      updateWalking();
    }
  }

  private void updateWalking() {
    List<EnemyGroup> attackers = world.attackers();
    if (!attackers.isEmpty()) {
      game.fight(attackers);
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
                partner = npc;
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
    } else if (Keys.confirm()) {
      advance();
    }
  }

  private void updateFeeding(float delta) {
    if (Keys.cancel() || !feeding.victimAlive()) {
      boolean died = !feeding.victimAlive();
      feeding = null;
      if (died) {
        // The rest of the script belongs to somebody who is gone.
        script = null;
      }
      advance();
      return;
    }
    drainTime += delta;
    if (Keys.confirmHeld() && drainTime >= DRAIN_SECONDS) {
      drainTime = 0;
      feeding.drain(1);
    }
  }

  /** Runs the script up to its next prompt, or ends the conversation. */
  private void advance() {
    prompt = null;
    option = 0;
    while (script != null && prompt == null && feeding == null) {
      switch (script.next().orElse(null)) {
        case null -> script = null;
        case Command.Warp warp -> {
          world.warp(warp.map(), warp.pos());
          view = new MapView(canvas, world.map(), 0);
          from = world.getState().getPosition();
        }
        case Command.Feed _ -> feeding = world.feedOn(partner);
        case Command.Prompt shown -> prompt = shown;
      }
    }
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
      view.figure(npc.pos().x(), npc.pos().y(), Direction.DOWN, MapView.VILLAGER);
      view.label(npc.name(), npc.pos().x(), npc.pos().y(), Color.WHITE);
    }
    for (EnemyGroup group : world.enemies()) {
      view.figure(group.pos().x(), group.pos().y(), Direction.DOWN, MapView.ENEMY);
      view.label("x" + group.units().size(), group.pos().x(), group.pos().y(), Color.SALMON);
    }
    view.figure(x, y, state.getFacing(), MapView.FEEDER);
    drawStatus(state);
    if (noticeLeft > 0 && !notice.isEmpty()) {
      canvas.panel(240, 6, 160, 30);
      canvas.centered(notice, 320, 14, Color.GOLD);
    }
    if (feeding != null) {
      drawFeeding();
    } else if (prompt instanceof Command.Say say) {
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
    int lines = state.getParty().size() * 2 + 1;
    canvas.panel(6, 6, STATUS_WIDTH, lines * 14f + 14);
    float y = 14;
    for (PartyMember member : state.getParty()) {
      boolean feeds = member.getDefinition().resourceSource() == ResourceSource.FEEDING;
      canvas.text(
          member.getDefinition().name() + "  L" + member.getLevel(),
          14,
          y,
          feeds ? MapView.FEEDER : MapView.SLAYER);
      y += 17;
      canvas.bar(14, y, 70, member.getHealth(), member.stats().maxHealth(), Color.SCARLET);
      canvas.bar(92, y, 70, member.getResource(), member.stats().maxResource(), Color.SKY);
      y += 11;
    }
    canvas.text("Notoriety " + state.variable(GameState.NOTORIETY), 14, y, Color.LIGHT_GRAY);
  }

  private void drawFeeding() {
    Npc victim = feeding.victim();
    canvas.dialogue(
        "Draining " + victim.name(),
        "Hold Enter to drain, Escape to let go. At zero they die.");
    canvas.bar(10, Canvas.HEIGHT - 25f, 300, feeding.lifeLeft(), victim.life(), Color.SCARLET);
  }
}
