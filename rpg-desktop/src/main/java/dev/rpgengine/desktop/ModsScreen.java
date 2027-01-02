package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.content.Mods;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/** All mods: first those that are switched on, in the order they are loaded, then the others. */
final class ModsScreen extends ScreenAdapter {

  /** Something that changes the list of mods. */
  @FunctionalInterface
  private interface Change {

    void apply() throws IOException;
  }

  @RequiredArgsConstructor
  private enum State {
    ON("On", Color.WHITE),
    OFF("Off", Color.GRAY),
    LEFT_OUT("On, but couldn't be loaded", Color.SALMON),
    /** A folder that isn't a mod, or the list itself. */
    BROKEN("Can't be used", Color.SALMON);

    private final String label;
    private final Color color;
  }

  /**
   * @param place the position in the order, or 0 for what isn't in it
   */
  @Builder
  private record Row(
      String name, State state, int place, String description, List<String> problems) {
    Row {
      description = description == null ? "" : description;
      problems = problems == null ? Collections.emptyList() : List.copyOf(problems);
    }
  }

  private static final int LEFT = 36;
  private static final int DETAILS = 246;
  private static final int WIDTH = 364;
  private static final int FIRST_ROW = 72;
  private static final int ROW = 22;
  private static final int VISIBLE = 14;

  /** Where the details have to end. */
  private static final int LAST_LINE = 370;

  private final RpgGame game;
  private final Canvas canvas;
  private final Mods mods;

  /** Whether the next change ends a game the player may want to save first. */
  private boolean playing;

  private boolean warned;
  private boolean changed;
  private String notice = "";
  private List<Row> rows;
  private int chosen;

  ModsScreen(RpgGame game, Mods mods, boolean playing) {
    this.game = game;
    this.canvas = game.getCanvas();
    this.mods = mods;
    this.playing = playing;
    this.rows = rows();
  }

  @Override
  public void render(float delta) {
    if (Keys.cancel()) {
      if (changed) {
        game.openTitle(null);
      } else {
        game.returnToTitle();
      }
      return;
    }
    if (!rows.isEmpty()) {
      int before = chosen;
      chosen = Keys.select(chosen, rows.size());
      if (chosen != before) {
        notice = "";
        warned = false;
      }
      act(rows.get(chosen));
    }
    draw();
  }

  private void act(Row row) {
    int step = Keys.sideways();
    boolean listed = row.place() > 0;
    if (Keys.confirm() && row.state() != State.BROKEN) {
      change(row, () -> toggle(row.name(), listed));
    } else if (step != 0 && listed) {
      change(row, () -> mods.move(row.name(), step));
    }
  }

  private void toggle(String id, boolean on) throws IOException {
    if (on) {
      mods.switchOff(id);
    } else {
      mods.switchOn(id);
    }
  }

  private void change(Row row, Change change) {
    if (playing && !warned) {
      warned = true;
      notice = "This ends your game, and what you haven't saved is lost. Again to go on";
      return;
    }
    try {
      change.apply();
    } catch (IOException e) {
      notice = e.getMessage();
      return;
    }
    notice = "";
    playing = false;
    changed = true;
    game.reload();
    rows = rows();
    List<String> names = rows.stream().map(Row::name).toList();
    // What is neither installed nor listed any more has no row.
    chosen = Math.max(0, names.indexOf(row.name()));
  }

  private List<Row> rows() {
    Mods.Result loaded = game.getLoaded();
    List<String> listed = mods.listed();
    List<Row> all = new ArrayList<>();
    for (int i = 0; i < listed.size(); i++) {
      String id = listed.get(i);
      all.add(
          Row.builder()
              .name(id)
              .state(loaded.active().contains(id) ? State.ON : State.LEFT_OUT)
              .place(i + 1)
              .description(description(loaded, id))
              .problems(problems(loaded, id))
              .build());
    }
    loaded.installed().stream()
        .filter(mod -> !listed.contains(mod.id()))
        .map(
            mod ->
                Row.builder()
                    .name(mod.id())
                    .state(State.OFF)
                    .description(mod.description())
                    .build())
        .forEach(all::add);
    loaded.rejected().stream()
        .filter(mod -> !listed.contains(mod.name()))
        .map(ModsScreen::broken)
        .forEach(all::add);
    loaded.unusable().stream().map(ModsScreen::broken).forEach(all::add);
    return all;
  }

  private void draw() {
    canvas.begin();
    canvas.panel(20, 20, 212, Canvas.HEIGHT - 84f);
    canvas.panel(232, 20, Canvas.WIDTH - 252f, Canvas.HEIGHT - 84f);
    canvas.text("Mods", LEFT, 36, Color.GOLD);
    int first = Math.max(0, chosen - VISIBLE + 1);
    for (int i = first; i < Math.min(rows.size(), first + VISIBLE); i++) {
      Row row = rows.get(i);
      canvas.text(
          row.place() > 0 ? row.place() + ". " + row.name() : row.name(),
          LEFT,
          FIRST_ROW + (i - first) * (float) ROW,
          i == chosen ? Color.GOLD : row.state().color);
    }
    if (rows.isEmpty()) {
      canvas.text("None yet", LEFT, FIRST_ROW, Color.GRAY);
      canvas.wrapped(
          "Put each mod's folder into " + game.getModFolder() + " and come back here.",
          DETAILS,
          FIRST_ROW,
          WIDTH,
          Color.LIGHT_GRAY);
    } else {
      drawDetails(rows.get(chosen));
    }
    canvas.centered(notice, Canvas.WIDTH / 2f, 424, Color.SALMON);
    canvas.centered(
        "Enter switches on or off, left and right change the order, Escape goes back",
        Canvas.WIDTH / 2f,
        446,
        Color.GRAY);
    canvas.end();
  }

  private void drawDetails(Row row) {
    canvas.text(row.name(), DETAILS, 36, Color.GOLD);
    canvas.text(row.state().label, DETAILS, 56, row.state().color);
    float y = 86;
    if (!row.description().isEmpty()) {
      y += canvas.wrapped(row.description(), DETAILS, y, WIDTH, Color.LIGHT_GRAY) + 18;
    }
    int shown = 0;
    while (shown < row.problems().size() && y < LAST_LINE) {
      y += canvas.wrapped(row.problems().get(shown), DETAILS, y, WIDTH, Color.SALMON) + 10;
      shown++;
    }
    if (shown < row.problems().size()) {
      canvas.text("and %d more".formatted(row.problems().size() - shown), DETAILS, y, Color.GRAY);
    }
  }

  private static String description(Mods.Result loaded, String id) {
    return loaded.installed().stream()
        .filter(mod -> mod.id().equals(id))
        .map(Mods.Installed::description)
        .findFirst()
        .orElse("");
  }

  private static List<String> problems(Mods.Result loaded, String id) {
    return loaded.rejected().stream()
        .filter(mod -> mod.name().equals(id))
        .flatMap(mod -> mod.problems().stream())
        .toList();
  }

  private static Row broken(Mods.Rejected mod) {
    return Row.builder().name(mod.name()).state(State.BROKEN).problems(mod.problems()).build();
  }
}
