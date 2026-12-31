package dev.rpgengine.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import dev.rpgengine.desktop.TileLayout.Piece;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;

/** The loaded picture of a tile set. */
final class TileSheet implements Disposable {

  @Getter private final TileSet tileSet;
  private final Texture texture;
  private final Map<Piece, TextureRegion> regions = new HashMap<>();

  TileSheet(TileSet tileSet) {
    this.tileSet = tileSet;
    this.texture = new Texture(Gdx.files.internal(tileSet.image()));
  }

  @Override
  public void dispose() {
    texture.dispose();
  }

  TextureRegion region(Piece piece) {
    return regions.computeIfAbsent(piece, this::cut);
  }

  private TextureRegion cut(Piece piece) {
    int size = tileSet.tileSize();
    int x = piece.tile() % tileSet.columns() * size;
    int y = piece.tile() / tileSet.columns() * size;
    int width = piece.right() == 0 ? size : size / 2;
    int height = piece.down() == 0 ? size : size / 2;
    TextureRegion region =
        new TextureRegion(
            texture,
            piece.right() > 0 ? x + width : x,
            piece.down() > 0 ? y + height : y,
            width,
            height);
    // The canvas counts downwards from the top.
    region.flip(false, true);
    return region;
  }
}
