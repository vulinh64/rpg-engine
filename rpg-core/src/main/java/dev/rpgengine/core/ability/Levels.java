package dev.rpgengine.core.ability;

import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Values that depend on a level, listed from level 1 on. The last one also counts beyond the list. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Levels {

  /** The value at a level; 0 if there are none. */
  public static int at(List<Integer> values, int level) {
    return values.isEmpty() ? 0 : values.get(Math.clamp(level, 1, values.size()) - 1);
  }
}
