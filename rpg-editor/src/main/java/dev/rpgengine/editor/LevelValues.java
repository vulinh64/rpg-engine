package dev.rpgengine.editor;

import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Changes lists that hold one value per level. A single value stands for all levels, and an empty
 * list for whatever is usual.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class LevelValues {

  static int at(List<Integer> values, int level, int usual) {
    return values.isEmpty() ? usual : values.get(Math.min(level, values.size()) - 1);
  }

  static List<Integer> with(List<Integer> values, int level, int value, int levels, int usual) {
    return shortest(
        IntStream.rangeClosed(1, levels)
            .mapToObj(each -> each == level ? value : at(values, each, usual))
            .toList());
  }

  /** Fits the values to another number of levels; new levels start like the last one. */
  static List<Integer> resized(List<Integer> values, int levels) {
    return values.isEmpty()
        ? values
        : shortest(
            IntStream.rangeClosed(1, levels).mapToObj(level -> at(values, level, 0)).toList());
  }

  private static List<Integer> shortest(List<Integer> values) {
    int first = values.getFirst();
    return Collections.frequency(values, first) == values.size() ? List.of(first) : values;
  }
}
