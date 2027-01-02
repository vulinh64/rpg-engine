package dev.rpgengine.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The main menu, shown first and with Escape while walking. */
final class TitleScreen extends ScreenAdapter {

  @RequiredArgsConstructor
  private enum Entry {
    START("Start the game"),
    DEBUG("Debug mode"),
    MODS("Mods"),
    /** Whether AI agents may play. */
    REMOTE("MCP"),
    EXIT("Exit");

    private final String label;
  }

  private static final float ROW = 27;

  private final RpgGame game;
  private final Canvas canvas;

  /** The game in progress, or null if there is none. */
  @Getter(AccessLevel.PACKAGE)
  private final Screen back;

  private final String title;
  private String notice;
  private Entry chosen = Entry.START;

  /** Whether the player knows that going on ends the game in progress. */
  private boolean warned;

  /** Whether the player knows that the save may not work without the mods it used. */
  private boolean loadAnyway;

  /**
   * @param back where Escape leads, or null if no game is in progress
   * @param notice a message to the player; empty for none
   * @param loadAnyway whether the message is that the save misses mods
   */
  TitleScreen(RpgGame game, String title, Screen back, String notice, boolean loadAnyway) {
    this.game = game;
    this.canvas = game.getCanvas();
    this.title = title;
    this.back = back;
    this.notice = notice;
    this.loadAnyway = loadAnyway;
  }

  @Override
  public void render(float delta) {
    if (Keys.cancel() && back != null) {
      game.setScreen(back);
      return;
    }
    if (Keys.load() && game.hasSave()) {
      game.load(loadAnyway);
      return;
    }
    Entry before = chosen;
    chosen = Keys.select(chosen);
    if (chosen != before) {
      warned = false;
      loadAnyway = false;
      notice = "";
    }
    if (Keys.confirm()) {
      confirm();
    }
    if (game.getScreen() == this) {
      draw();
    }
  }

  private void confirm() {
    boolean playing = back != null && !game.isDebugging();
    // The mods warn on their own, as looking at them does no harm. MCP ends nothing.
    if (playing && !warned && chosen != Entry.MODS && chosen != Entry.REMOTE) {
      warned = true;
      loadAnyway = false;
      notice = "What you haven't saved will be lost. Enter again to go on";
      return;
    }
    switch (chosen) {
      case START -> game.newGame();
      case DEBUG -> game.openDebug();
      case MODS -> game.openMods(playing);
      case REMOTE -> game.openMcp();
      case EXIT -> Gdx.app.exit();
    }
  }

  private void draw() {
    canvas.begin();
    canvas.centered(title, 320, 120, Color.GOLD);
    canvas.panel(210, 170, 220, 152);
    for (Entry entry : Entry.values()) {
      canvas.centered(
          entry == Entry.REMOTE ? entry.label + (game.getRemote().isOn() ? ": on" : ": off") : entry.label,
          320,
          184 + entry.ordinal() * ROW,
          entry == chosen ? Color.GOLD : Color.WHITE);
    }
    canvas.centeredLines(notice, 320, 334, 560, Color.SALMON);
    canvas.centered("Arrows choose, Enter confirms, F1 shows the keys", 320, 390, Color.GRAY);
    if (game.hasSave()) {
      canvas.centered("F9 loads your save", 320, 412, Color.GRAY);
    }
    if (back != null) {
      canvas.centered("Escape goes back to the game", 320, 434, Color.GRAY);
    }
    canvas.end();
  }
}
