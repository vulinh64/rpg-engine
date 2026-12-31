package dev.rpgengine.core.item;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** The items the party carries, by id. */
public final class Inventory {

  private final Map<String, Integer> counts = new TreeMap<>();

  public int count(String item) {
    return counts.getOrDefault(item, 0);
  }

  public Map<String, Integer> contents() {
    return Collections.unmodifiableMap(counts);
  }

  public void add(String item, int count) {
    if (count <= 0) {
      throw new IllegalArgumentException("Can't add " + count + " of " + item);
    }
    counts.merge(item, count, Integer::sum);
  }

  public void removeOne(String item) {
    if (count(item) == 0) {
      throw new IllegalArgumentException("No " + item + " left");
    }
    counts.computeIfPresent(item, (_, count) -> count == 1 ? null : count - 1);
  }
}
