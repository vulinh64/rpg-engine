package dev.rpgengine.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import java.nio.file.Path;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DesktopLauncher {

  public static void main(String[] args) {
    Path home = Path.of(System.getProperty("user.home"), ".my-rpg");
    new Lwjgl3Application(new RpgGame(home), configuration());
  }

  static Lwjgl3ApplicationConfiguration configuration() {
    Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
    config.setTitle("RPG Engine");
    config.setWindowedMode(Canvas.WIDTH * 3 / 2, Canvas.HEIGHT * 3 / 2);
    config.useVsync(true);
    config.setForegroundFPS(60);
    return config;
  }
}
