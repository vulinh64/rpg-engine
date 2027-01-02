package dev.rpgengine.desktop;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/** Draws boxes and text on a fixed-size virtual screen with the origin in the top left corner. */
final class Canvas implements Disposable {

  /**
   * A piece of text as it was drawn.
   *
   * @param marked whether it stands out: chosen in a menu, or in gold
   * @param tag whether it belongs to something on the map
   */
  @Builder
  record Text(String text, float x, float y, boolean marked, boolean tag) {}

  static final int WIDTH = 640;
  static final int HEIGHT = 480;
  static final int LINE = 18;

  private static final int PADDING = 10;
  private static final int MENU_ROWS = 20;
  private static final float LARGE = 1.5f;
  private static final Color PANEL = new Color(0x14141ee6);
  private static final Color BORDER = new Color(0x8c8ca0ff);
  private static final Color SELECTED = new Color(0x4a3f78ff);

  private final OrthographicCamera camera = new OrthographicCamera();
  private final FitViewport viewport = new FitViewport(WIDTH, HEIGHT, camera);
  private final SpriteBatch batch = new SpriteBatch();
  private final BitmapFont font = new BitmapFont(true);
  private final GlyphLayout layout = new GlyphLayout();
  private final List<Text> drawn = new ArrayList<>();
  private final Texture pixel;

  /** Whether the text being drawn is a {@link #tag}. */
  private boolean tagging;

  Canvas() {
    camera.setToOrtho(true, WIDTH, HEIGHT);
    Pixmap white = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
    white.setColor(Color.WHITE);
    white.fill();
    pixel = new Texture(white);
    white.dispose();
  }

  @Override
  public void dispose() {
    batch.dispose();
    font.dispose();
    pixel.dispose();
  }

  void resize(int width, int height) {
    // A minimised window reports size 0, which a viewport can't handle.
    if (width > 0 && height > 0) {
      viewport.update(width, height, true);
    }
  }

  void begin() {
    drawn.clear();
    ScreenUtils.clear(Color.BLACK);
    viewport.apply();
    batch.setProjectionMatrix(camera.combined);
    batch.begin();
  }

  void end() {
    batch.end();
  }

  void box(float x, float y, float width, float height, Color color) {
    batch.setColor(color);
    batch.draw(pixel, x, y, width, height);
  }

  void text(String text, float x, float y, Color color) {
    note(text, x, y, color == Color.GOLD);
    font.setColor(color);
    font.draw(batch, text, x, y);
  }

  void image(TextureRegion image, float x, float y, float width, float height) {
    image(image, x, y, width, height, Color.WHITE);
  }

  void image(TextureRegion image, float x, float y, float width, float height, Color tint) {
    batch.setColor(tint);
    batch.draw(image, x, y, width, height);
  }

  void centered(String text, float centerX, float y, Color color) {
    layout.setText(font, text);
    text(text, centerX - layout.width / 2, y, color);
  }

  /** Breaks the text into lines and returns how high they are together. */
  float wrapped(String text, float x, float y, float width, Color color) {
    note(text, x, y, color == Color.GOLD);
    font.setColor(color);
    return Math.abs(font.draw(batch, text, x, y, width, Align.left, true).height);
  }

  /** The same with every line in the middle. */
  void centeredLines(String text, float centerX, float y, float width, Color color) {
    note(text, centerX - width / 2, y, color == Color.GOLD);
    font.setColor(color);
    font.draw(batch, text, centerX - width / 2, y, width, Align.center, true);
  }

  /** Text that ends at {@code right}. */
  void right(String text, float right, float y, Color color) {
    layout.setText(font, text);
    text(text, right - layout.width, y, color);
  }

  /** Centred text on a dark background, readable on top of anything. */
  void tag(String text, float centerX, float y, Color color) {
    layout.setText(font, text);
    box(centerX - layout.width / 2 - 3, y - 3, layout.width + 6, LINE, PANEL);
    tagging = true;
    centered(text, centerX, y, color);
    tagging = false;
  }

  /** A tag in large letters. */
  void largeTag(String text, float centerX, float y, Color color) {
    font.getData().setScale(LARGE);
    layout.setText(font, text);
    box(centerX - layout.width / 2 - 5, y - 4, layout.width + 10, LINE * LARGE, PANEL);
    centered(text, centerX, y, color);
    font.getData().setScale(1);
  }

  /** A full-width text box at the bottom of the screen. */
  void dialogue(String speaker, String text) {
    int height = 100;
    int top = HEIGHT - height;
    panel(0, top, WIDTH, height);
    int y = top + PADDING;
    if (speaker != null) {
      text(speaker, PADDING, y, Color.GOLD);
      y += LINE;
    }
    font.setColor(Color.WHITE);
    note(text == null ? "" : text, PADDING, y, false);
    font.draw(batch, text == null ? "" : text, PADDING, y, WIDTH - 2f * PADDING, Align.left, true);
  }

  /**
   * A list with one highlighted entry; its bottom edge sits at {@code bottom}. One too long for the
   * screen scrolls with the selection, one too wide moves to the left.
   */
  void menu(List<String> all, int chosen, int left, int bottom) {
    int first = Math.max(0, chosen - MENU_ROWS + 1);
    List<String> entries = all.subList(first, Math.min(all.size(), first + MENU_ROWS));
    int selected = chosen - first;
    float width = 0;
    for (String entry : entries) {
      layout.setText(font, entry);
      width = Math.max(width, layout.width);
    }
    int height = entries.size() * LINE + 2 * PADDING;
    int top = bottom - height;
    float x = Math.min(left, WIDTH - width - 2 * PADDING - 6);
    panel(x, top, width + 2 * PADDING, height);
    for (int i = 0; i < entries.size(); i++) {
      int y = top + PADDING + i * LINE;
      if (i == selected) {
        box(x + 2, y - 2f, width + 2 * PADDING - 4, LINE, SELECTED);
      }
      note(entries.get(i), x + PADDING, y, i == selected);
      font.setColor(Color.WHITE);
      font.draw(batch, entries.get(i), x + PADDING, y);
    }
  }

  void panel(float x, float y, float width, float height) {
    box(x, y, width, height, BORDER);
    box(x + 1, y + 1, width - 2, height - 2, PANEL);
  }

  void bar(float x, float y, float width, int value, int max, Color color) {
    box(x, y, width, 5, Color.DARK_GRAY);
    if (max > 0) {
      box(x, y, width * value / max, 5, color);
    }
  }

  /** All text of the last picture, in the order it was drawn. */
  List<Text> drawn() {
    return List.copyOf(drawn);
  }

  private void note(String text, float x, float y, boolean marked) {
    drawn.add(Text.builder().text(text).x(x).y(y).marked(marked).tag(tagging).build());
  }
}
