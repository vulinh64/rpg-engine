package dev.rpgengine.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import dev.rpgengine.core.grid.Direction;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;

/** The loaded pictures of a figure set. */
final class FigureSheets implements Disposable {

  static final int SIZE = 16;
  static final int STANDING = 0;
  static final int WALK_FRAMES = 4;
  static final int ATTACKING = 4;
  static final int IMPACT_SIZE = 32;
  static final int IMPACT_FRAMES = 4;

  private static final int ALPHA = 0xff;

  @Getter private final FigureSet figureSet;
  @Getter private final TextureRegion shadow;
  private final Map<String, Texture> textures = new HashMap<>();

  /** The same pictures in plain white. */
  private final Map<String, Texture> silhouettes = new HashMap<>();

  FigureSheets(FigureSet figureSet) {
    this.figureSet = figureSet;
    figureSet.impacts().values().forEach(this::load);
    for (FigureSet.Look look : figureSet.looks().values()) {
      load(look.image());
      silhouettes.computeIfAbsent(look.image(), this::whiten);
    }
    this.shadow = new TextureRegion(load(figureSet.shadow()));
    shadow.flip(false, true);
  }

  @Override
  public void dispose() {
    textures.values().forEach(Texture::dispose);
    silhouettes.values().forEach(Texture::dispose);
  }

  /**
   * @param pose a walk frame, or {@link #ATTACKING}, which falls back to standing
   */
  TextureRegion region(String id, Direction facing, int pose) {
    return cut(textures.get(figureSet.look(id).image()), facing, pose);
  }

  /** The shape of a figure in white. */
  TextureRegion silhouette(String id, Direction facing, int pose) {
    return cut(silhouettes.get(figureSet.look(id).image()), facing, pose);
  }

  TextureRegion impact(Impact impact, int frame) {
    TextureRegion region =
        new TextureRegion(
            textures.get(figureSet.impacts().get(impact)),
            frame * IMPACT_SIZE,
            0,
            IMPACT_SIZE,
            IMPACT_SIZE);
    region.flip(false, true);
    return region;
  }

  private Texture load(String image) {
    return textures.computeIfAbsent(
        image, name -> new Texture(Gdx.files.internal(figureSet.folder() + name)));
  }

  private Texture whiten(String image) {
    Pixmap picture = new Pixmap(Gdx.files.internal(figureSet.folder() + image));
    Pixmap white = new Pixmap(picture.getWidth(), picture.getHeight(), Pixmap.Format.RGBA8888);
    white.setColor(Color.WHITE);
    for (int y = 0; y < picture.getHeight(); y++) {
      for (int x = 0; x < picture.getWidth(); x++) {
        if ((picture.getPixel(x, y) & ALPHA) != 0) {
          white.drawPixel(x, y);
        }
      }
    }
    Texture texture = new Texture(white);
    picture.dispose();
    white.dispose();
    return texture;
  }

  private static TextureRegion cut(Texture texture, Direction facing, int pose) {
    int row = pose * SIZE < texture.getHeight() ? pose : STANDING;
    TextureRegion region =
        new TextureRegion(texture, column(facing) * SIZE, row * SIZE, SIZE, SIZE);
    // The canvas counts downwards from the top.
    region.flip(false, true);
    return region;
  }

  private static int column(Direction facing) {
    return switch (facing) {
      case DOWN -> 0;
      case UP -> 1;
      case LEFT -> 2;
      case RIGHT -> 3;
    };
  }
}
