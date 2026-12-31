package dev.rpgengine.desktop;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.World;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import lombok.Getter;

/** Owns the game data and switches between exploring and fighting. */
public final class RpgGame extends Game {

  private static final String CONTENT_PATH = "demo/game.json";

  @Getter private Canvas canvas;
  @Getter private World world;
  private GameContent content;

  @Override
  public void create() {
    try (InputStream json = Gdx.files.internal(CONTENT_PATH).read()) {
      content = ContentLoader.load(json);
    } catch (IOException e) {
      throw new UncheckedIOException("Can't read " + CONTENT_PATH, e);
    }
    Gdx.graphics.setTitle(content.title());
    canvas = new Canvas();
    newGame();
  }

  @Override
  public void resize(int width, int height) {
    canvas.resize(width, height);
    super.resize(width, height);
  }

  @Override
  public void dispose() {
    super.dispose();
    if (canvas != null) {
      canvas.dispose();
    }
  }

  void newGame() {
    world = World.newGame(content, Dice.random());
    explore();
  }

  void explore() {
    setScreen(new WorldScreen(this));
  }

  void fight(List<EnemyGroup> groups) {
    setScreen(new BattleScreen(this, groups));
  }
}
