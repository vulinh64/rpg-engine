package dev.rpgengine.editor;

import atlantafx.base.theme.Styles;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.world.Arena;
import dev.rpgengine.core.world.Encounter;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Training;
import dev.rpgengine.core.world.Trial;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lombok.Builder;

/** Lets the computer fight a battle many times with the data as it is now, saved or not. */
final class TrialView extends VBox {

  /** A line of the results. */
  @Builder
  record Result(String enemies, Arena.Setup setup, Trial trial) {}

  private static final int STEP = 5;
  private static final List<Integer> FIGHTS = List.of(100, 300, 1000);

  private final Workspace workspace;
  private final VBox controls = new VBox(16);
  private final TableView<Result> results = new TableView<>();
  private final Button test = new Button("Test");
  private final Button sweep = new Button("Test every " + STEP + " levels");
  private final Label note = new Label();
  private List<String> units = List.of();
  private String map;
  private int partyLevel = 1;
  private int enemyLevel = 1;
  private Training training = Training.POINTS_SPENT;
  private int fights = FIGHTS.get(1);
  private boolean running;

  TrialView(Workspace workspace) {
    super(16);
    this.workspace = workspace;
    setPadding(new Insets(20));
    Encounter.all(workspace.getContent()).stream().findFirst().ifPresent(this::use);
    test.setId("test");
    test.getStyleClass().add(Styles.ACCENT);
    test.setOnAction(_ -> run(List.of(setup(partyLevel, enemyLevel))));
    sweep.setId("sweep");
    sweep.setOnAction(_ -> run(everyFewLevels()));
    Button clear = new Button("Clear results");
    clear.setOnAction(_ -> results.getItems().clear());
    note.setId("trial-note");
    fillTable();
    VBox.setVgrow(results, Priority.ALWAYS);
    HBox buttons = new HBox(10, test, sweep, clear, note);
    buttons.setAlignment(Pos.CENTER_LEFT);
    getChildren().addAll(controls, buttons, results);
    workspace.onChange(this::refresh);
    appear();
  }

  /** Makes the controls anew, because monsters may have come, gone or changed their names. */
  void appear() {
    GameContent content = workspace.getContent();
    Map<String, String> monsters = names(content);
    units = units.stream().filter(monsters::containsKey).toList();
    controls.getChildren().setAll(enemies(content, monsters), settings(content));
    refresh();
  }

  private Node enemies(GameContent content, Map<String, String> monsters) {
    MenuButton groups = new MenuButton("Use a group from the maps");
    groups.setId("groups");
    for (Encounter encounter : Encounter.all(content)) {
      MenuItem item =
          new MenuItem(
              "%s, level %d: %s"
                  .formatted(encounter.id(), encounter.level(), describe(encounter.units())));
      item.setOnAction(
          _ -> {
            use(encounter);
            appear();
          });
      groups.getItems().add(item);
    }
    MenuButton add = new MenuButton("Add monster");
    add.setId("add-monster");
    monsters.forEach(
        (id, name) -> {
          MenuItem item = new MenuItem(name);
          item.setOnAction(_ -> changeUnits(Lists.with(units, id)));
          add.getItems().add(item);
        });
    FlowPane chosen = new FlowPane(8, 8, groups, add);
    for (int i = 0; i < units.size(); i++) {
      int index = i;
      Button unit = new Button(monsters.get(units.get(i)) + "  \u00d7");
      unit.setId("enemy-" + i);
      unit.setOnAction(_ -> changeUnits(Lists.without(units, index)));
      chosen.getChildren().add(unit);
    }
    return Fields.labelled("Enemies; click one to take it out", chosen);
  }

  private Node settings(GameContent content) {
    List<GameMap> maps = Arena.maps(content);
    return new FlowPane(
        14,
        12,
        Fields.labelled(
            "Party level",
            Fields.choice(
                "party-level",
                levels(content),
                Math.min(partyLevel, content.levelCap()),
                String::valueOf,
                level -> partyLevel = level)),
        Fields.labelled(
            "Enemy level",
            Fields.choice(
                "enemy-level",
                levels(content),
                Math.min(enemyLevel, content.levelCap()),
                String::valueOf,
                level -> enemyLevel = level)),
        Fields.labelled(
            "Heroes' spells",
            Fields.choice(
                "training",
                List.of(Training.values()),
                training,
                TrialView::describe,
                chosen -> training = chosen)),
        Fields.labelled(
            "Map",
            Fields.choice(
                "map",
                maps,
                maps.stream().filter(each -> each.id().equals(map)).findFirst().orElse(null),
                GameMap::name,
                chosen -> map = chosen.id())),
        Fields.labelled(
            "Fights",
            Fields.choice(
                "fights", FIGHTS, fights, String::valueOf, chosen -> fights = chosen)));
  }

  private void use(Encounter encounter) {
    units = encounter.units();
    map = encounter.map();
    partyLevel = encounter.level();
    enemyLevel = encounter.level();
  }

  private void changeUnits(List<String> changed) {
    units = changed;
    // Later, because the button that caused it is about to be replaced.
    Platform.runLater(this::appear);
  }

  private void refresh() {
    boolean flawed = !workspace.getProblems().isEmpty();
    boolean ready = !running && !flawed && !units.isEmpty() && map != null;
    test.setDisable(!ready);
    sweep.setDisable(!ready);
    if (running) {
      note.setText("Fighting...");
    } else if (flawed) {
      note.setText("Solve the problems below first.");
    } else {
      note.setText("The computer plays both sides, without equipment.");
    }
  }

  private Arena.Setup setup(int party, int enemy) {
    return Arena.Setup.builder()
        .map(map)
        .partyLevel(party)
        .enemyLevel(enemy)
        .units(units)
        .training(training)
        .build();
  }

  /** Both sides at the same level: 1, 5, 10 and so on. */
  private List<Arena.Setup> everyFewLevels() {
    int levelCap = workspace.getContent().levelCap();
    return Stream.concat(
            Stream.of(1), IntStream.rangeClosed(1, levelCap / STEP).mapToObj(i -> i * STEP))
        .map(level -> setup(level, level))
        .toList();
  }

  /** Fights on a thread of its own, so the window stays usable. */
  private void run(List<Arena.Setup> setups) {
    GameContent content = workspace.getContent();
    String enemies = describe(units);
    int count = fights;
    running = true;
    refresh();
    Thread.ofPlatform()
        .daemon()
        .start(
            () -> {
              List<Result> found = new ArrayList<>();
              String failure = null;
              try {
                for (Arena.Setup setup : setups) {
                  found.add(
                      Result.builder()
                          .enemies(enemies)
                          .setup(setup)
                          .trial(Trial.run(content, setup, count))
                          .build());
                }
              } catch (RuntimeException e) {
                failure = "The fight broke off: " + e.getMessage();
              }
              String message = failure;
              Platform.runLater(() -> finish(found, message));
            });
  }

  private void finish(List<Result> found, String failure) {
    running = false;
    results.getItems().addAll(0, found);
    refresh();
    if (failure != null) {
      note.setText(failure);
    }
  }

  private void fillTable() {
    results.setId("results");
    results.setPlaceholder(new Label("No results yet."));
    results.getColumns().add(column("Enemies", 230, Result::enemies));
    results.getColumns().add(column("Party level", 95, result -> result.setup().partyLevel()));
    results.getColumns().add(column("Enemy level", 110, result -> result.setup().enemyLevel()));
    results
        .getColumns()
        .add(column("Heroes' spells", 170, result -> describe(result.setup().training())));
    results.getColumns().add(column("Won, %", 80, result -> result.trial().percentWon()));
    results.getColumns().add(column("Rounds", 80, result -> rounded(result.trial().rounds())));
    results
        .getColumns()
        .add(column("HP left, %", 95, result -> rounded(result.trial().healthLeft())));
    results.getColumns().add(column("Heroes down", 115, result -> rounded(result.trial().fallen())));
    results
        .getColumns()
        .add(column("Never ended", 105, result -> result.trial().undecided()));
  }

  private String describe(List<String> ids) {
    Map<String, String> names = names(workspace.getContent());
    Map<String, Long> counts =
        ids.stream()
            .collect(
                Collectors.groupingBy(
                    id -> names.getOrDefault(id, id), LinkedHashMap::new, Collectors.counting()));
    return counts.entrySet().stream()
        .map(entry -> entry.getValue() + " " + entry.getKey())
        .collect(Collectors.joining(", "));
  }

  private static String describe(Training training) {
    return switch (training) {
      case BEGINNER -> "As at the start";
      case POINTS_SPENT -> "Skill points spent";
      case MASTER -> "Everything mastered";
    };
  }

  private static Map<String, String> names(GameContent content) {
    Map<String, String> names = new LinkedHashMap<>();
    content.monsters().forEach(monster -> names.put(monster.id(), monster.name()));
    return names;
  }

  private static List<Integer> levels(GameContent content) {
    return IntStream.rangeClosed(1, content.levelCap()).boxed().toList();
  }

  private static double rounded(double value) {
    return Math.round(value * 10) / 10.0;
  }

  private static <C> TableColumn<Result, C> column(
      String title, int width, Function<Result, C> value) {
    TableColumn<Result, C> column = new TableColumn<>(title);
    column.setPrefWidth(width);
    column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
    return column;
  }
}
