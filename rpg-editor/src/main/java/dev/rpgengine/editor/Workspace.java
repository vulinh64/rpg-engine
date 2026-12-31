package dev.rpgengine.editor;

import dev.rpgengine.core.content.ContentFolder;
import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import lombok.Getter;

/** The game data being edited, with everything that can be undone. Knows nothing of the screen. */
final class Workspace {

  private final ContentFolder folder;
  private final Deque<GameContent> undoable = new ArrayDeque<>();
  private final Deque<GameContent> redoable = new ArrayDeque<>();
  private final List<Runnable> listeners = new ArrayList<>();
  @Getter private GameContent content;
  private GameContent saved;

  /** Everything wrong with the content. Has to be empty for saving. */
  @Getter private List<String> problems;

  /** What the last change was made to; null if the next change starts a new step. */
  private String lastField;

  private Workspace(ContentFolder folder) throws IOException {
    this.folder = folder;
    this.content = folder.read();
    this.saved = content;
    this.problems = ContentLoader.problems(content);
  }

  static Workspace open(Path path) throws IOException {
    return new Workspace(new ContentFolder(path));
  }

  Path path() {
    return folder.getPath();
  }

  void onChange(Runnable listener) {
    listeners.add(listener);
  }

  /** Changes to the same field in a row, such as typing a name, are undone together. */
  void change(String field, GameContent changed) {
    if (changed.equals(content)) {
      return;
    }
    if (!field.equals(lastField)) {
      undoable.push(content);
    }
    redoable.clear();
    show(changed);
    lastField = field;
  }

  boolean canUndo() {
    return !undoable.isEmpty();
  }

  boolean canRedo() {
    return !redoable.isEmpty();
  }

  void undo() {
    if (canUndo()) {
      redoable.push(content);
      show(undoable.pop());
    }
  }

  void redo() {
    if (canRedo()) {
      undoable.push(content);
      show(redoable.pop());
    }
  }

  boolean isDirty() {
    return !content.equals(saved);
  }

  /** What would be wrong after the change that isn't wrong now. */
  List<String> brokenBy(GameContent changed) {
    List<String> broken = new ArrayList<>(ContentLoader.problems(changed));
    broken.removeAll(problems);
    return broken;
  }

  void save() throws IOException {
    if (!problems.isEmpty()) {
      throw new IOException("Solve the problems first:\n" + String.join("\n", problems));
    }
    folder.write(content);
    saved = content;
    show(content);
  }

  private void show(GameContent shown) {
    content = shown;
    problems = ContentLoader.problems(shown);
    lastField = null;
    listeners.forEach(Runnable::run);
  }
}
