package dev.rpgengine.editor;

import atlantafx.base.theme.PrimerDark;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

/** The editor's window. Takes the folder with the game data as its argument, or asks for it. */
public final class EditorApp extends Application {

  private static final KeyCombination SAVE = control(KeyCode.S);
  private static final KeyCombination UNDO = control(KeyCode.Z);
  private static final KeyCombination REDO = control(KeyCode.Y);
  private static final KeyCombination REDO_TOO =
      new KeyCodeCombination(KeyCode.Z, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);

  private Stage stage;
  private Workspace workspace;

  @Override
  public void start(Stage window) {
    stage = window;
    setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());
    Scene scene = new Scene(new BorderPane(), 1180, 760);
    scene.getStylesheets().add(stylesheet());
    scene.addEventFilter(KeyEvent.KEY_PRESSED, this::shortcut);
    stage.setScene(scene);
    stage.setOnCloseRequest(
        event -> {
          if (!mayLeave()) {
            event.consume();
          }
        });
    stage.show();
    List<String> arguments = getParameters().getRaw();
    if (arguments.isEmpty()) {
      choose();
    } else {
      open(Path.of(arguments.getFirst()));
    }
  }

  static String stylesheet() {
    return Objects.requireNonNull(EditorApp.class.getResource("/editor.css")).toExternalForm();
  }

  private void choose() {
    if (!mayLeave()) {
      return;
    }
    DirectoryChooser chooser = new DirectoryChooser();
    chooser.setTitle("Folder with game.json");
    if (workspace != null) {
      chooser.setInitialDirectory(workspace.path().toAbsolutePath().toFile());
    }
    File folder = chooser.showDialog(stage);
    if (folder != null) {
      open(folder.toPath());
    }
  }

  private void open(Path folder) {
    try {
      workspace = Workspace.open(folder);
    } catch (IOException e) {
      Dialogs.error("Can't open " + folder, List.of(String.valueOf(e.getMessage())));
      return;
    }
    workspace.onChange(this::nameWindow);
    stage.getScene().setRoot(new EditorView(workspace, this::save, this::choose));
    nameWindow();
  }

  private void nameWindow() {
    stage.setTitle(
        (workspace.isDirty() ? "* " : "") + workspace.getContent().title() + " - RPG Editor");
  }

  private boolean save() {
    try {
      workspace.save();
      return true;
    } catch (IOException e) {
      Dialogs.error("Not saved", List.of(String.valueOf(e.getMessage())));
      return false;
    }
  }

  /** Asks what to do with unsaved changes, if there are any. */
  private boolean mayLeave() {
    if (workspace == null || !workspace.isDirty()) {
      return true;
    }
    ButtonType save = new ButtonType("Save", ButtonBar.ButtonData.YES);
    ButtonType discard = new ButtonType("Discard", ButtonBar.ButtonData.NO);
    boolean savable = workspace.getProblems().isEmpty();
    Alert alert =
        new Alert(
            Alert.AlertType.CONFIRMATION,
            savable ? "Save them first?" : "They can't be saved before the problems are solved.");
    alert.setHeaderText("There are unsaved changes");
    alert.getButtonTypes().setAll(discard, ButtonType.CANCEL);
    if (savable) {
      alert.getButtonTypes().addFirst(save);
    }
    Optional<ButtonType> answer = alert.showAndWait();
    return answer.filter(discard::equals).isPresent()
        || answer.filter(save::equals).isPresent() && save();
  }

  /** Comes before the text fields, whose own undo knows only their own text. */
  private void shortcut(KeyEvent event) {
    if (workspace == null) {
      return;
    }
    if (SAVE.match(event)) {
      if (workspace.isDirty() && workspace.getProblems().isEmpty()) {
        save();
      }
    } else if (UNDO.match(event)) {
      workspace.undo();
    } else if (REDO.match(event) || REDO_TOO.match(event)) {
      workspace.redo();
    } else {
      return;
    }
    event.consume();
  }

  private static KeyCombination control(KeyCode key) {
    return new KeyCodeCombination(key, KeyCombination.CONTROL_DOWN);
  }
}
