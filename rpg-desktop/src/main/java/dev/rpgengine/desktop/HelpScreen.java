package dev.rpgengine.desktop;

import com.badlogic.gdx.Screen;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Lists the controls. Leaving goes back to the screen it was opened from. */
@RequiredArgsConstructor
final class HelpScreen extends ScreenAdapter {

  @Builder
  private record Line(String keys, String effect) {}

  private static final int LEFT = 50;
  private static final int EFFECT = 230;
  private static final int LINE = 17;

  private static final List<Line> ANYWHERE =
      List.of(
          line("Arrows or WASD", "Walk, move the cursor, choose in menus"),
          line("Enter or Space", "Talk, open chests, confirm"),
          line("Escape or Backspace", "Go back"),
          line("F1", "This help"));
  private static final List<Line> WALKING =
      List.of(
          line("I", "Items and equipment"),
          line("K", "Skills: spend skill points"),
          line("J", "Quests"),
          line("M", "Map of the world"),
          line("F5 / F9", "Save / load"),
          line("F2", "Test arena"),
          line("Escape", "Main menu"));
  private static final List<Line> BATTLE =
      List.of(
          line("Enter", "Pick a hero, a blue tile, then an action"),
          line("Left or Right in the menu", "Turn the hero"),
          line("Enter on empty ground", "Next hero, or flee"),
          line("Escape", "Pick another tile; again takes the move back"),
          line("Tab", "End your turn"),
          line("Hold Enter or Space", "Speed up the animations"));

  private final RpgGame game;

  @Getter(AccessLevel.PACKAGE)
  private final Screen back;

  private final Canvas canvas;

  @Override
  public void render(float delta) {
    if (Keys.cancel() || Keys.confirm()) {
      game.setScreen(back);
      return;
    }
    draw();
  }

  private void draw() {
    canvas.begin();
    canvas.panel(30, 20, Canvas.WIDTH - 60f, Canvas.HEIGHT - 40f);
    canvas.centered("Controls", Canvas.WIDTH / 2f, 34, Color.GOLD);
    int y = section("Anywhere", ANYWHERE, 62);
    y = section("Walking", WALKING, y);
    section("Battle", BATTLE, y);
    canvas.centered("F1 or Escape closes this", Canvas.WIDTH / 2f, 432, Color.GRAY);
    canvas.end();
  }

  /** Returns where the next section starts. */
  private int section(String title, List<Line> lines, int top) {
    canvas.text(title, LEFT, top, Color.SKY);
    int y = top + LINE;
    for (Line line : lines) {
      canvas.text(line.keys(), LEFT + 10f, y, Color.WHITE);
      canvas.text(line.effect(), EFFECT, y, Color.LIGHT_GRAY);
      y += LINE;
    }
    return y + 12;
  }

  private static Line line(String keys, String effect) {
    return Line.builder().keys(keys).effect(effect).build();
  }
}
