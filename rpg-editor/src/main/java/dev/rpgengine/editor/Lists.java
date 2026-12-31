package dev.rpgengine.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Changed copies of lists. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class Lists {

  static <T> List<T> replaced(List<T> all, int index, T entry) {
    List<T> changed = new ArrayList<>(all);
    changed.set(index, entry);
    return changed;
  }

  static <T> List<T> without(List<T> all, int index) {
    List<T> changed = new ArrayList<>(all);
    changed.remove(index);
    return changed;
  }

  static <T> List<T> with(List<T> all, T entry) {
    List<T> changed = new ArrayList<>(all);
    changed.add(entry);
    return changed;
  }

  static <T> List<T> movedUp(List<T> all, int index) {
    List<T> changed = new ArrayList<>(all);
    Collections.swap(changed, index, index - 1);
    return changed;
  }
}
