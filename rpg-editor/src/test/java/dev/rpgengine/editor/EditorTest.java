package dev.rpgengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import atlantafx.base.theme.PrimerDark;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Works the editor's controls on a copy of the demo's data, without a display. */
class EditorTest {

  private static final Path DEMO = Path.of("../rpg-desktop/src/main/resources/demo");

  @TempDir private Path folder;
  private Workspace workspace;
  private EditorView view;
  private Stage stage;

  @BeforeAll
  static void startJavaFx() throws Exception {
    CompletableFuture<Void> started = new CompletableFuture<>();
    Platform.startup(() -> started.complete(null));
    started.get(20, TimeUnit.SECONDS);
    Platform.setImplicitExit(false);
  }

  @BeforeEach
  void open() throws Exception {
    copyJson(DEMO, folder);
    copyJson(DEMO.resolve("maps"), Files.createDirectory(folder.resolve("maps")));
    workspace = Workspace.open(folder);
    onScreen(
        () -> {
          Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());
          view = new EditorView(workspace, () -> {}, () -> {});
          Scene scene = new Scene(view, 1180, 760);
          scene.getStylesheets().add(EditorApp.stylesheet());
          stage = new Stage();
          stage.setScene(scene);
          stage.show();
        });
  }

  @AfterEach
  void close() throws Exception {
    onScreen(stage::close);
  }

  @Test
  void editingASpellIsSavedAndLeavesTheRestAlone() throws Exception {
    String items = Files.readString(folder.resolve("items.json"));
    type("#name", "Fire Dart");
    type("#cost-2", "9");
    type("#ability-0-3", "31");
    choose("#shape", AreaShape.LINE);
    choose("#size-4", 5);

    SkillDefinition spell = spell("fireball");
    assertEquals("Fire Dart", spell.name());
    assertEquals(List.of(6, 9, 18, 26), spell.cost());
    assertEquals(List.of(2, 2, 2, 5), spell.size());
    assertTrue(
        spell
            .abilities()
            .contains(
                Ability.Damage.builder()
                    .element(Element.FIRE)
                    .amount(List.of(16, 56, 31, 136))
                    .build()));
    save();

    assertFalse(workspace.isDirty());
    assertEquals(workspace.getContent(), Workspace.open(folder).getContent());
    assertEquals(items, Files.readString(folder.resolve("items.json")));
  }

  @Test
  void changingTheLevelsKeepsTheValues() throws Exception {
    choose("#levels", 5);
    assertEquals(List.of(6, 12, 18, 26, 26), spell("fireball").cost());
    choose("#levels", 2);
    assertEquals(List.of(6, 12), spell("fireball").cost());
    assertEquals(List.of(), workspace.getProblems());
  }

  @Test
  void typingIsUndoneInOneStepAndShowsAgain() throws Exception {
    type("#name", "F");
    type("#name", "Fl");
    type("#name", "Flame");
    assertTrue(workspace.isDirty());

    onScreen(() -> this.<Button>find("#undo").fire());

    assertFalse(workspace.isDirty());
    assertEquals("Fireball", this.<TextField>find("#name").getText());
    onScreen(() -> this.<Button>find("#redo").fire());
    assertEquals("Flame", spell("fireball").name());
  }

  @Test
  void aMistakeIsShownAndBlocksSaving() throws Exception {
    onScreen(() -> this.<Button>find("#ability-1-remove").fire());
    onScreen(() -> this.<Button>find("#ability-0-remove").fire());

    assertEquals(List.of("skill fireball: has no abilities"), workspace.getProblems());
    assertTrue(this.<Button>find("#save").isDisabled());
    assertEquals("1 problem to solve before saving", this.<Label>find("#state").getText());

    onScreen(() -> this.<MenuButton>find("#ability-add").getItems().getFirst().fire());
    assertEquals(List.of(), workspace.getProblems());
    assertFalse(this.<Button>find("#save").isDisabled());
  }

  @Test
  void whatIsInUseCannotBeDeleted() throws Exception {
    EntryPane<?> spells = pane(0);
    onScreen(() -> assertFalse(spells.delete().isEmpty()));
    assertFalse(workspace.isDirty());

    onScreen(
        () -> {
          spells.create("Fireball");
          assertEquals("Fireball", spell("fireball-2").name());
          assertEquals(List.of(), workspace.getProblems());
          assertEquals(List.of(), spells.delete());
        });
    assertFalse(workspace.isDirty());
  }

  @Test
  void anItemCanBecomeEquipment() throws Exception {
    onScreen(
        () -> {
          this.<TabPane>find(".tab-pane").getSelectionModel().select(1);
          pane(1).create("Frost Edge");
        });
    choose("#kind", ItemKind.EQUIPMENT);
    onScreen(() -> this.<MenuButton>find("#on-hit-add").getItems().getFirst().fire());
    onScreen(() -> this.<MenuButton>find("#ability-add").getItems().getFirst().fire());
    choose("#slot", EquipmentSlot.HEAD);

    ItemDefinition item = workspace.getContent().itemsById().get("frost-edge");
    assertEquals(EquipmentSlot.HEAD, item.slot());
    assertEquals(1, item.onHit().size());
    assertEquals(1, item.abilities().size());
    assertEquals(List.of(), workspace.getProblems());
  }

  private SkillDefinition spell(String id) {
    return workspace.getContent().skillsById().get(id);
  }

  @Test
  void aSpellCanBecomePassiveAndHeroesLearnItLater() throws Exception {
    choose("#target", SkillTarget.PASSIVE);
    assertEquals(List.of("skill fireball: has no abilities"), workspace.getProblems());
    onScreen(() -> assertNull(view.lookup("#cost-1")));
    onScreen(() -> this.<MenuButton>find("#ability-add").getItems().get(4).fire());
    type("#ability-0-3", "2");
    openTab(2);
    type("#spell-1-from", "12");

    Ability.Shorten shorten = (Ability.Shorten) spell("fireball").abilities().getFirst();
    assertEquals(List.of(1, 1, 2, 1), shorten.turns());
    assertEquals(12, workspace.getContent().unit("fighter").skills().get(1).fromLevel());
    assertEquals(List.of(), workspace.getProblems());
    save();
    assertEquals(workspace.getContent(), Workspace.open(folder).getContent());
  }

  @Test
  void aSpellPicksTheLevelOfAStatus() throws Exception {
    onScreen(
        () -> {
          ComboBox<Choice> status = find("#ability-1-choice");
          status.setValue(Choice.find(status.getItems(), "brittle"));
        });
    type("#ability-1-strength-4", "3");
    Ability.Inflict inflict = (Ability.Inflict) spell("fireball").abilities().get(1);
    assertEquals(List.of(1, 1, 1, 3), inflict.strength());
    assertEquals(List.of(), workspace.getProblems());
    type("#ability-1-strength-4", "9");
    assertEquals(1, workspace.getProblems().size());
    type("#ability-1-strength-4", "4");
    onScreen(() -> this.<MenuButton>find("#ability-add").getItems().get(6).fire());
    onScreen(() -> this.<MenuButton>find("#ability-add").getItems().get(7).fire());
    assertTrue(spell("fireball").abilities().contains(new Ability.Dispel()));
    save();
    assertEquals(workspace.getContent(), Workspace.open(folder).getContent());
  }

  @Test
  void aFightShowsTheEffectOfUnsavedChanges() throws Exception {
    openTab(5);
    choose("#fights", 100);
    TableView<TrialView.Result> results = find("#results");
    fight("#test", results, 1);
    int before = results.getItems().getFirst().trial().percentWon();
    assertTrue(before > 50, before + "% won");

    openTab(3);
    type("#weapon", "400");
    openTab(5);
    fight("#test", results, 2);
    int after = results.getItems().getFirst().trial().percentWon();
    assertTrue(after < before - 20, "%d%% won, then %d%%".formatted(before, after));

    fight("#sweep", results, 9);
    assertEquals(
        List.of(1, 5, 10, 15, 20, 25, 30),
        results.getItems().stream().limit(7).map(result -> result.setup().partyLevel()).toList());

    openTab(3);
    type("#name", "");
    openTab(5);
    assertTrue(this.<Button>find("#test").isDisabled());
  }

  private void fight(String button, TableView<?> results, int expected) throws Exception {
    onScreen(() -> this.<Button>find(button).fire());
    for (int i = 0; i < 300 && results.getItems().size() < expected; i++) {
      Thread.sleep(100);
    }
    onScreen(() -> assertEquals(expected, results.getItems().size()));
  }

  @Test
  void aHerosPreviewFollowsItsGrowth() throws Exception {
    openTab(2);
    choose("#preview-level", 30);
    type("#vitality-target", "50");
    type("#armor", "7");

    UnitDefinition hero = workspace.getContent().unit("fighter");
    Stats stats = hero.growth().at(30, 30);
    assertEquals(50, stats.vitality());
    assertEquals(String.valueOf(stats.maxHealth()), this.<Label>find("#preview-1-0").getText());
    assertEquals(String.valueOf(stats.defence() + 7), this.<Label>find("#preview-1-3").getText());

    choose("#spell-3-level", 2);
    onScreen(() -> this.<Button>find("#spell-3-up").fire());
    onScreen(() -> this.<Button>find("#spell-0-remove").fire());
    hero = workspace.getContent().unit("fighter");
    assertEquals(
        List.of("thunder-beam", "zap", "thunder-cone"),
        hero.skills().stream().map(KnownSkill::skill).limit(3).toList());
    assertEquals(2, hero.skills().get(1).level());
    // The chosen level survives the new controls.
    assertEquals(30, this.<ComboBox<Integer>>find("#preview-level").getValue());
    assertEquals(List.of(), workspace.getProblems());
  }

  @Test
  void aMonsterCanBeInventedWithLootAndSaved() throws Exception {
    openTab(3);
    onScreen(() -> pane(3).create("Hero A"));
    onScreen(() -> pane(3).create("Ice Bat"));
    onScreen(() -> this.<CheckBox>find("#weak-FIRE").setSelected(true));
    type("#resist-ICE", "8");
    onScreen(() -> this.<CheckBox>find("#is-UNDEAD").setSelected(true));
    onScreen(() -> this.<CheckBox>find("#is-REGEN").setSelected(true));
    type("#regen", "5");
    int health = workspace.getContent().unit("ice-bat").growth().at(30, 30).maxHealth();
    type("#extra-HP-target", "120");
    type("#block-frozen", "100");
    onScreen(() -> this.<MenuButton>find("#drop-add").getItems().getFirst().fire());
    onScreen(
        () -> {
          ComboBox<Choice> carries = find("#carries");
          carries.setValue(carries.getItems().get(1));
        });
    type("#carries-chance", "35");
    onScreen(() -> this.<MenuButton>find("#spell-add").getItems().getFirst().fire());

    UnitDefinition bat = workspace.getContent().unit("ice-bat");
    assertEquals(Set.of(Element.FIRE), bat.weaknesses());
    assertEquals(Set.of(Property.UNDEAD, Property.REGEN), bat.properties());
    assertEquals(5, bat.regenPercent());
    assertEquals(Map.of(Element.ICE, 8), bat.resistances());
    assertEquals(35, bat.carries().chance());
    assertEquals(health + 120, bat.growth().at(30, 30).maxHealth());
    assertEquals(1, bat.drops().size());
    assertEquals(List.of(), workspace.getProblems());

    type("#accuracy", "300");
    assertEquals(
        List.of("unit ice-bat: accuracy has to be from 0 to 100"), workspace.getProblems());
    type("#accuracy", "80");
    save();
    assertEquals(workspace.getContent(), Workspace.open(folder).getContent());
  }

  @Test
  void aStatusCanWardOffOthers() throws Exception {
    openTab(4);
    onScreen(() -> pane(4).create("Stone Skin"));
    onScreen(
        () -> {
          ComboBox<Choice> nullifies = find("#nullifies");
          nullifies.setValue(Choice.find(nullifies.getItems(), "PHYSICAL"));
        });
    onScreen(() -> this.<CheckBox>find("#prevents-stunned").setSelected(true));
    onScreen(() -> this.<CheckBox>find("#buff").setSelected(true));
    onScreen(() -> this.<MenuButton>find("#ability-add").getItems().getFirst().fire());
    type("#ability-0-1", "-4");

    StatusDefinition skin = workspace.getContent().statusesById().get("stone-skin");
    assertEquals(Element.PHYSICAL, skin.nullifies());
    assertEquals(Set.of("stunned"), skin.prevents());
    assertEquals(-4, skin.bonus().strength());
    assertTrue(skin.buff());
    assertEquals(List.of(), workspace.getProblems());
    save();
    assertEquals(workspace.getContent(), Workspace.open(folder).getContent());
  }

  private EntryPane<?> pane(int tab) {
    return (EntryPane<?>) this.<TabPane>find(".tab-pane").getTabs().get(tab).getContent();
  }

  private void openTab(int tab) throws Exception {
    onScreen(() -> this.<TabPane>find(".tab-pane").getSelectionModel().select(tab));
  }

  private void save() throws Exception {
    onScreen(
        () -> {
          try {
            workspace.save();
          } catch (IOException e) {
            throw new UncheckedIOException(e);
          }
        });
  }

  private void type(String field, String text) throws Exception {
    onScreen(() -> this.<TextField>find(field).setText(text));
  }

  private <C> void choose(String field, C value) throws Exception {
    onScreen(() -> this.<ComboBox<C>>find(field).setValue(value));
  }

  /** Finds a control on the open tab. */
  @SuppressWarnings("unchecked")
  private <N> N find(String selector) {
    return (N)
        view.lookupAll(selector).stream()
            .filter(EditorTest::isShown)
            .findFirst()
            .orElseThrow(() -> new AssertionError("No " + selector));
  }

  private static boolean isShown(Node node) {
    return node == null || node.isVisible() && isShown(node.getParent());
  }

  /** Copies the data files that are directly in a folder. */
  private static void copyJson(Path from, Path to) throws IOException {
    try (Stream<Path> files = Files.list(from)) {
      for (Path file : files.filter(name -> name.toString().endsWith(".json")).toList()) {
        Files.copy(file, to.resolve(file.getFileName()));
      }
    }
  }

  /** Runs something as the screen does, and waits for what it puts off until later. */
  private static void onScreen(Runnable action) throws Exception {
    CompletableFuture<Void> done = new CompletableFuture<>();
    Platform.runLater(
        () -> {
          try {
            action.run();
            Platform.runLater(() -> done.complete(null));
          } catch (Throwable e) {
            done.completeExceptionally(e);
          }
        });
    done.get(20, TimeUnit.SECONDS);
  }
}
