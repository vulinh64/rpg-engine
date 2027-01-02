package dev.rpgengine.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import java.io.IOException;
import java.util.Optional;

/** Lets AI agents play, and shows how to set them up for it. */
final class McpScreen extends ScreenAdapter {

  private enum Entry {
    SWITCH,
    COPY,
    SKILL,
    BACK
  }

  private static final int LEFT = 36;
  private static final int WIDTH = Canvas.WIDTH - 2 * LEFT;
  private static final int FIRST_ROW = 100;
  private static final int ROW = 22;
  private static final int BUTTON_WIDTH = 300;
  private static final int NOTICE_TOP = 190;
  private static final int SETUP_TOP = 226;
  private static final int SETUP_HEIGHT = 208;
  private static final Color HIGHLIGHT = new Color(0x4a3f78ff);

  private final RpgGame game;
  private final Canvas canvas;
  private final Optional<String> setup = McpSetup.find();
  private Entry chosen = Entry.SWITCH;
  private String notice = "";

  McpScreen(RpgGame game) {
    this.game = game;
    this.canvas = game.getCanvas();
  }

  @Override
  public void render(float delta) {
    if (Keys.cancel()) {
      game.returnToTitle();
      return;
    }
    chosen = Keys.select(chosen);
    if (Keys.confirm()) {
      confirm();
    }
    if (game.getScreen() == this) {
      draw();
    }
  }

  private void confirm() {
    switch (chosen) {
      case SWITCH -> notice = game.switchRemote();
      case COPY ->
          setup.ifPresent(
              json -> {
                Gdx.app.getClipboard().setContents(json);
                notice = "Copied. Paste it into your agent's MCP settings";
              });
      case SKILL -> notice = exportSkill();
      case BACK -> game.returnToTitle();
    }
  }

  private String exportSkill() {
    try {
      return "Saved. Copy its folder to your agent's skills: " + AgentSkill.export(game.getHome());
    } catch (IOException e) {
      return "The guide can't be saved: " + e.getMessage();
    }
  }

  private void draw() {
    canvas.begin();
    canvas.panel(20, 20, Canvas.WIDTH - 40f, Canvas.HEIGHT - 40f);
    canvas.text("MCP", LEFT, 34, Color.GOLD);
    canvas.wrapped(
        "Lets an AI agent that knows MCP play in this window while you watch. It uses your save, "
            + "and your keys still work. Always off when the game starts.",
        LEFT,
        54,
        WIDTH,
        Color.LIGHT_GRAY);
    for (Entry entry : Entry.values()) {
      float y = FIRST_ROW + entry.ordinal() * (float) ROW;
      if (entry == chosen) {
        canvas.box(LEFT - 6f, y - 4, BUTTON_WIDTH, ROW - 2f, HIGHLIGHT);
      }
      canvas.text(label(entry), LEFT, y, entry == chosen ? Color.GOLD : Color.WHITE);
    }
    canvas.wrapped(notice, LEFT, NOTICE_TOP, WIDTH, Color.LIME);
    canvas.text(
        "Setup, once: add this to your agent's MCP settings and restart it.",
        LEFT,
        SETUP_TOP,
        Color.SKY);
    canvas.panel(LEFT - 6f, SETUP_TOP + 20f, WIDTH + 12f, SETUP_HEIGHT);
    canvas.wrapped(
        setup.orElse("The server is missing. Build it with ./mvnw package and come back."),
        LEFT + 4f,
        SETUP_TOP + 30f,
        WIDTH - 8f,
        Color.WHITE);
    canvas.end();
  }

  private String label(Entry entry) {
    return switch (entry) {
      case SWITCH -> "MCP: " + (game.getRemote().isOn() ? "on" : "off");
      case COPY -> setup.isPresent() ? "Copy the setup" : "Copy the setup  (can't)";
      case SKILL -> "Save SKILL.md, a guide for agents";
      case BACK -> "Back";
    };
  }
}
