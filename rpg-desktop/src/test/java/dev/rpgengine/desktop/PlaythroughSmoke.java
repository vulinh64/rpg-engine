package dev.rpgengine.desktop;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import dev.rpgengine.core.save.SaveFile;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.List;

/**
 * Plays the real client in a hidden window with scripted key presses and saves screenshots. Needs a
 * display, so it is run by hand and not as a unit test. Argument: the output folder.
 *
 * <p>Steps: a key name presses that key for one frame, {@code NAME*n} holds it for n frames, {@code
 * wait*n} waits, {@code shot:name} saves a picture.
 */
public final class PlaythroughSmoke extends ApplicationAdapter {

  private static final List<String> STEPS =
      List.of(
          "wait*5", "shot:1-village",
          "Right*2", "wait*15", "Enter", "wait*2", "shot:2-dialogue",
          "Enter", "wait*2", "Down", "wait*2", "shot:3-choice",
          "Enter", "wait*2", "Enter*60", "shot:4-feeding",
          "Escape", "wait*2", "Enter", "wait*5",
          // Loading brings the party back from the step it takes after saving.
          "F5", "wait*2", "shot:5-saved", "Down*2", "wait*12", "F9", "wait*2", "shot:6-loaded",
          // Around the farmer, along the road and down to the beasts.
          "Down*2", "wait*12", "Right*105", "wait*12", "Down*40", "wait*12", "shot:7-battle",
          "Enter", "wait*2", "shot:8-move",
          "Enter", "wait*2", "shot:9-menu",
          "Down", "wait*1", "Down", "wait*1", "Enter", "wait*2", "shot:10-aim",
          "Enter", "wait*5", "Tab", "wait*200", "shot:11-enemies-moved");

  private final RpgGame game;
  private final String folder;
  private int step;
  private int framesLeft;
  private int key = -1;
  private boolean justPressed;

  private PlaythroughSmoke(String folder) {
    this.folder = folder;
    this.game = new RpgGame(new SaveFile(Path.of(folder, "save.json")));
  }

  public static void main(String[] args) {
    Lwjgl3ApplicationConfiguration config = DesktopLauncher.configuration();
    config.setInitialVisible(false);
    config.disableAudio(true);
    // The time step is fixed, so running flat out changes nothing but the duration.
    config.useVsync(false);
    config.setForegroundFPS(0);
    new Lwjgl3Application(new PlaythroughSmoke(args[0]), config);
  }

  @Override
  public void create() {
    Input real = Gdx.input;
    Gdx.input =
        (Input)
            Proxy.newProxyInstance(
                Input.class.getClassLoader(),
                new Class<?>[] {Input.class},
                (_, method, args) -> {
                  if (method.getName().equals("isKeyPressed")) {
                    return args[0].equals(key);
                  }
                  if (method.getName().equals("isKeyJustPressed")) {
                    return justPressed && args[0].equals(key);
                  }
                  try {
                    return method.invoke(real, args);
                  } catch (InvocationTargetException e) {
                    throw e.getCause();
                  }
                });
    game.create();
  }

  @Override
  public void resize(int width, int height) {
    game.resize(width, height);
  }

  @Override
  public void render() {
    justPressed = false;
    if (framesLeft == 0) {
      key = -1;
      if (step == STEPS.size()) {
        Gdx.app.exit();
        return;
      }
      begin(STEPS.get(step++));
    }
    framesLeft = Math.max(0, framesLeft - 1);
    // A fixed time step keeps the walk the same on every machine.
    game.getScreen().render(1 / 60f);
  }

  @Override
  public void dispose() {
    game.dispose();
  }

  private void begin(String action) {
    if (action.startsWith("shot:")) {
      game.getScreen().render(0);
      Pixmap picture =
          Pixmap.createFromFrameBuffer(
              0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
      FileHandle file = Gdx.files.absolute(new File(folder, action.substring(5) + ".png").getPath());
      PixmapIO.writePNG(file, picture, 6, true);
      picture.dispose();
      return;
    }
    String[] parts = action.split("\\*");
    framesLeft = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
    if (!parts[0].equals("wait")) {
      key = Input.Keys.valueOf(parts[0]);
      justPressed = true;
    }
  }
}
