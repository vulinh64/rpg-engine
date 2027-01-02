package dev.rpgengine.mcp;

import dev.rpgengine.desktop.GameControl;
import dev.rpgengine.desktop.RemoteClient;
import dev.rpgengine.desktop.RemoteGame;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;

/**
 * Finds a game to play when one is needed: the one the player has open, if programs may play it, or
 * else a new one in a window of its own. Windows belong to the main thread, which stays in {@link
 * #run} for that.
 */
@RequiredArgsConstructor
final class GameHost {

  /** Asks {@link #run} to return. */
  private static final Supplier<RemoteGame> END = () -> null;

  private final Path home;
  private final boolean hidden;
  private final BlockingQueue<Supplier<RemoteGame>> openings = new LinkedBlockingQueue<>();
  private GameControl game;

  /** Shows one window after the other until {@link #end}. */
  void run() throws InterruptedException {
    for (RemoteGame next = openings.take().get(); next != null; next = openings.take().get()) {
      next.run();
    }
  }

  synchronized GameControl game() {
    if (game == null || game.isClosed()) {
      game =
          RemoteClient.toPlayersGame().map(GameControl.class::cast).orElseGet(this::open);
    }
    return game;
  }

  /** Whether it is the game that the player has opened. */
  synchronized boolean isPlayers() {
    return game instanceof RemoteClient;
  }

  synchronized void close() {
    if (game != null) {
      game.close();
    }
  }

  void end() {
    openings.add(END);
    close();
  }

  private GameControl open() {
    RemoteGame opened = RemoteGame.forProgram(home, hidden);
    openings.add(() -> opened);
    return opened;
  }
}
