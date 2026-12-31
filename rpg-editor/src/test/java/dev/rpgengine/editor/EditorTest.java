package dev.rpgengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import atlantafx.base.theme.PrimerDark;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.SkillDefinition;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TabPane;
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
    for (String file :
        List.of(
            "game.json", "statuses.json", "spells.json", "items.json", "heroes.json",
            "monsters.json")) {
      Files.copy(DEMO.resolve(file), folder.resolve(file));
    }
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

    SkillDefinition spell = spell("firebolt");
    assertEquals("Fire Dart", spell.name());
    assertEquals(List.of(6, 9, 11, 14), spell.cost());
    assertEquals(List.of(2, 2, 2, 5), spell.size());
    assertTrue(
        spell
            .abilities()
            .contains(
                Ability.Damage.builder()
                    .element(Element.FIRE)
                    .amount(List.of(10, 19, 31, 43))
                    .build()));
    onScreen(
        () -> {
          try {
            workspace.save();
          } catch (IOException e) {
            throw new UncheckedIOException(e);
          }
        });

    assertFalse(workspace.isDirty());
    assertEquals(workspace.getContent(), Workspace.open(folder).getContent());
    assertEquals(items, Files.readString(folder.resolve("items.json")));
  }

  @Test
  void changingTheLevelsKeepsTheValues() throws Exception {
    choose("#levels", 5);
    assertEquals(List.of(6, 8, 11, 14, 14), spell("firebolt").cost());
    choose("#levels", 2);
    assertEquals(List.of(6, 8), spell("firebolt").cost());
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
    assertEquals("Firebolt", this.<TextField>find("#name").getText());
    onScreen(() -> this.<Button>find("#redo").fire());
    assertEquals("Flame", spell("firebolt").name());
  }

  @Test
  void aMistakeIsShownAndBlocksSaving() throws Exception {
    onScreen(() -> this.<Button>find("#ability-1-remove").fire());
    onScreen(() -> this.<Button>find("#ability-0-remove").fire());

    assertEquals(List.of("skill firebolt: has no abilities"), workspace.getProblems());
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
          spells.create("Firebolt");
          assertEquals("Firebolt", spell("firebolt-2").name());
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

  private EntryPane<?> pane(int tab) {
    return (EntryPane<?>) this.<TabPane>find(".tab-pane").getTabs().get(tab).getContent();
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
