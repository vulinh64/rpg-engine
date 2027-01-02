package dev.rpgengine.desktop;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Pathfinder;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.World;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;
import java.util.function.Supplier;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The game in a window that a program can play: it presses keys as a player would and reads what is
 * on the screen. Every call waits until the game does. {@link #run} needs the main thread,
 * everything else another one.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class RemoteGame implements GameControl {

  /** A key and how often to press it. */
  @Builder
  record KeyPress(int key, int times) {

    static KeyPress parse(String text) {
      String[] parts = text.strip().split("\\*", 2);
      String name = parts[0].strip();
      int key = name.isEmpty() ? -1 : Input.Keys.valueOf(capitalized(name));
      int times;
      try {
        times = parts.length == 1 ? 1 : Integer.parseInt(parts[1].strip());
      } catch (NumberFormatException _) {
        times = 0;
      }
      if (key < 0 || times < 1) {
        throw new IllegalArgumentException("Unknown key: " + text);
      }
      return builder().key(key).times(times).build();
    }

    private static String capitalized(String name) {
      return name.substring(0, 1).toUpperCase(Locale.ROOT)
          + name.substring(1).toLowerCase(Locale.ROOT);
    }
  }

  /** Draws the window and carries out requests in between. */
  private final class Window extends ApplicationAdapter {

    @Override
    public void create() {
      Gdx.input = keys.over(Gdx.input);
      game.create();
    }

    @Override
    public void resize(int width, int height) {
      game.resize(width, height);
    }

    @Override
    public void render() {
      Runnable request = requests.poll();
      if (request == null) {
        keys.listen(true);
        game.frame(Gdx.graphics.getDeltaTime());
      } else {
        request.run();
      }
    }

    @Override
    public void dispose() {
      game.dispose();
    }
  }

  private static final float FRAME = 1 / 60f;

  /** How much faster than usual everything happens after a key, when somebody may be watching. */
  private static final int WATCHED_SPEED = 3;

  private static final int HIDDEN_SPEED = 20;

  /** The game waits if it does so for as many looks in a row: what comes next may take a frame. */
  private static final int CALM = 2;

  /** Far longer than any turn takes. */
  private static final int MOST_LOOKS = 10_000;

  private static final int MOST_PRESSES = 200;
  private static final int ANSWER_SECONDS = 30;
  private static final Set<String> TABLES =
      Set.of("party", "rows", "people", "enemies", "exits", "units");

  private final RpgGame game;
  private final boolean hidden;
  private final VirtualKeys keys = new VirtualKeys();
  private final BlockingQueue<Runnable> requests = new LinkedBlockingQueue<>();
  private final CompletableFuture<Void> closed = new CompletableFuture<>();

  /** The tables as they were told last. They are only told again when they have changed. */
  private final Map<String, Object> told = new HashMap<>();

  /**
   * A game for a person, who can let programs in from the main menu.
   *
   * @param socket where they come in
   */
  static RemoteGame forPlayer(Path home, Path socket) {
    RpgGame game = new RpgGame(home);
    RemoteGame remote = new RemoteGame(game, false);
    game.getRemote().setDoor(new RemoteServer(socket, remote));
    return remote;
  }

  /**
   * A game for a program.
   *
   * @param home the folder for the save, the mods and the copy of the game data
   * @param hidden whether to play without showing the window
   */
  public static RemoteGame forProgram(Path home, boolean hidden) {
    RpgGame game = new RpgGame(home);
    game.getRemote().flip();
    return new RemoteGame(game, hidden);
  }

  /** Shows the game until its window is closed. */
  public void run() {
    Lwjgl3ApplicationConfiguration config = DesktopLauncher.configuration();
    if (hidden) {
      config.setInitialVisible(false);
      config.useVsync(false);
    }
    try {
      new Lwjgl3Application(new Window(), config);
    } finally {
      closed.complete(null);
      if (game.getRemote().isOn()) {
        game.getRemote().flip();
      }
    }
  }

  @Override
  public boolean isClosed() {
    return closed.isDone();
  }

  @Override
  public void close() {
    if (!isClosed()) {
      requests.add(Gdx.app::exit);
      closed.join();
    }
  }

  @Override
  public synchronized Map<String, Object> look() {
    told.clear();
    return tell("");
  }

  /** What a player sees now, without the tables that are still the same. */
  private Map<String, Object> tell(String note) {
    settle();
    Map<String, Object> view = ask(() -> ScreenReader.read(game));
    view.entrySet()
        .removeIf(
            entry ->
                TABLES.contains(entry.getKey())
                    && entry.getValue().equals(told.put(entry.getKey(), entry.getValue())));
    if (!note.isEmpty()) {
      view.put("note", note);
    }
    return view;
  }

  @Override
  public synchronized byte[] picture() {
    settle();
    return ask(
        () -> {
          game.frame(0);
          Pixmap picture =
              Pixmap.createFromFrameBuffer(
                  0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
          PixmapIO.PNG png = new PixmapIO.PNG();
          try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            png.write(bytes, picture);
            return bytes.toByteArray();
          } catch (IOException e) {
            throw new UncheckedIOException(e);
          } finally {
            png.dispose();
            picture.dispose();
          }
        });
  }

  @Override
  public synchronized Map<String, Object> press(List<String> names) {
    List<KeyPress> presses = names.stream().map(KeyPress::parse).toList();
    if (presses.stream().mapToInt(KeyPress::times).sum() > MOST_PRESSES) {
      throw new IllegalArgumentException("At most " + MOST_PRESSES + " presses at once");
    }
    for (int i = 0; i < presses.size(); i++) {
      KeyPress press = presses.get(i);
      Screen before = ask(game::getScreen);
      for (int time = 1; time <= press.times(); time++) {
        press(press.key());
        boolean more = time < press.times();
        if (more && ask(game::getScreen) != before) {
          return tell(
              "stopped at %s after %d of %d: another screen came up"
                  .formatted(names.get(i), time, press.times()));
        }
      }
    }
    return tell("");
  }

  @Override
  public synchronized Map<String, Object> goTo(int x, int y) {
    settle();
    GridPos target = GridPos.of(x, y);
    Screen screen = ask(game::getScreen);
    if (screen instanceof BattleScreen battle) {
      point(battle, target);
      return tell("");
    } else if (screen instanceof WorldScreen world) {
      if (ask(world::talking)) {
        throw new IllegalArgumentException("Finish the conversation first, with Enter");
      }
      return tell(walk(screen, target));
    }
    throw new IllegalArgumentException("There is nowhere to go on this screen");
  }

  private void point(BattleScreen battle, GridPos target) {
    if (!ask(battle::pointing) || !battle.getMap().contains(target)) {
      throw new IllegalArgumentException("The cursor can't go there now");
    }
    while (!ask(battle::getCursor).equals(target)) {
      press(keyFor(Direction.towards(ask(battle::getCursor), target)));
    }
  }

  /** Returns why it ended early; empty if it didn't. */
  private String walk(Screen screen, GridPos target) {
    World world = ask(game::getWorld);
    GameMap map = ask(world::map);
    List<GridPos> path =
        ask(() -> plan(world, target))
            .orElseThrow(() -> new IllegalArgumentException("There is no way there"));
    for (GridPos next : path) {
      GridPos here = ask(() -> world.getState().getPosition());
      if (next.equals(here)) {
        continue;
      }
      press(keyFor(Direction.towards(here, next)));
      if (ask(game::getScreen) != screen || !ask(world::map).equals(map)) {
        return next.equals(target) ? "" : "the walk was interrupted";
      }
    }
    GridPos here = ask(() -> world.getState().getPosition());
    if (!here.equals(target)) {
      press(keyFor(Direction.towards(here, target)));
    }
    return "";
  }

  private void press(int key) {
    ask(
        () -> {
          keys.press(key);
          keys.listen(false);
          try {
            game.frame(FRAME);
          } finally {
            keys.release();
          }
          return null;
        });
    settle();
  }

  /** Lets the game go on until it waits for the player. */
  private void settle() {
    int calm = 0;
    for (int i = 0; i < MOST_LOOKS && calm < CALM; i++) {
      calm = ask(this::advance) ? calm + 1 : 0;
    }
    if (calm < CALM) {
      throw new IllegalStateException("The game doesn't come to rest");
    }
  }

  private boolean advance() {
    for (int i = 0; i < (hidden ? HIDDEN_SPEED : WATCHED_SPEED); i++) {
      keys.listen(i == 0);
      game.frame(FRAME);
    }
    return switch (game.getScreen()) {
      case WorldScreen world -> world.idle();
      case BattleScreen battle -> battle.idle();
      default -> true;
    };
  }

  /** Has the thread of the window work something out between two pictures. */
  private <T> T ask(Supplier<T> question) {
    if (!game.getRemote().isOn()) {
      throw new IllegalStateException(
          "The player has turned MCP off. Only they can turn it on again, in the main menu");
    }
    CompletableFuture<T> answer = new CompletableFuture<>();
    requests.add(
        () -> {
          try {
            answer.complete(question.get());
          } catch (RuntimeException e) {
            answer.completeExceptionally(e);
          }
        });
    try {
      CompletableFuture.anyOf(answer, closed).get(ANSWER_SECONDS, TimeUnit.SECONDS);
      if (!answer.isDone()) {
        throw new IllegalStateException("The game's window was closed");
      }
      return answer.get();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted", e);
    } catch (ExecutionException e) {
      throw new IllegalStateException("The game failed: " + e.getCause(), e.getCause());
    } catch (TimeoutException e) {
      throw new IllegalStateException("The game doesn't answer", e);
    }
  }

  /** The way to a tile or next to it, around enemies if possible. Ways out are only for going there. */
  static Optional<List<GridPos>> plan(World world, GridPos target) {
    GameMap map = world.map();
    Predicate<GridPos> free =
        pos ->
            map.walkable(pos)
                && world.npcs().stream().noneMatch(npc -> npc.pos().equals(pos))
                && world.enemies().stream().noneMatch(group -> group.pos().equals(pos))
                && (pos.equals(target)
                    || map.exits().stream().noneMatch(exit -> exit.pos().equals(pos)));
    Predicate<GridPos> safe =
        pos ->
            world.enemies().stream()
                .allMatch(group -> group.pos().distanceTo(pos) > group.aggroRadius());
    Predicate<GridPos> there =
        free.test(target) ? target::equals : pos -> canTalk(map, pos, target);
    GridPos start = world.getState().getPosition();
    return Pathfinder.path(start, there, free.and(safe))
        .or(() -> Pathfinder.path(start, there, free));
  }

  /** Whether the tiles are beside each other, or with only a counter between them. */
  private static boolean canTalk(GameMap map, GridPos from, GridPos to) {
    GridPos next = from.step(Direction.towards(from, to));
    return next.equals(to)
        || (map.contains(next)
            && map.isCounter(next)
            && next.step(Direction.towards(from, to)).equals(to));
  }

  private static int keyFor(Direction direction) {
    return switch (direction) {
      case UP -> Input.Keys.UP;
      case RIGHT -> Input.Keys.RIGHT;
      case DOWN -> Input.Keys.DOWN;
      case LEFT -> Input.Keys.LEFT;
    };
  }
}
