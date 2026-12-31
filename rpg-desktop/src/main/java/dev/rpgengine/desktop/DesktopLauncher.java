package dev.rpgengine.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import dev.rpgengine.core.save.SaveFile;
import java.nio.file.Path;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DesktopLauncher {

  public static void main(String[] args) {
    SaveFile save = new SaveFile(dataFolder().resolve("rpg-engine/save.json"));
    new Lwjgl3Application(new RpgGame(save), configuration());
  }

  static Lwjgl3ApplicationConfiguration configuration() {
    Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
    config.setTitle("RPG Engine");
    config.setWindowedMode(Canvas.WIDTH * 3 / 2, Canvas.HEIGHT * 3 / 2);
    config.useVsync(true);
    config.setForegroundFPS(60);
    return config;
  }

  /** Where Linux programs keep a user's data; the variable only counts when it is absolute. */
  private static Path dataFolder() {
    Path configured = Path.of(Objects.requireNonNullElse(System.getenv("XDG_DATA_HOME"), ""));
    return configured.isAbsolute()
        ? configured
        : Path.of(System.getProperty("user.home"), ".local", "share");
  }
}
