package dev.rpgengine.core.grid;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Breadth-first search on a grid where every step costs the same. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Pathfinder {

  /** Tiles within {@code maxSteps}, nearest first, mapped to their step count. Includes start. */
  public static Map<GridPos, Integer> reachable(
      GridPos start, int maxSteps, Predicate<GridPos> passable) {
    Map<GridPos, Integer> steps = new LinkedHashMap<>();
    Deque<GridPos> queue = new ArrayDeque<>();
    steps.put(start, 0);
    queue.add(start);
    while (!queue.isEmpty()) {
      GridPos current = queue.remove();
      int nextStep = steps.get(current) + 1;
      if (nextStep > maxSteps) {
        break;
      }
      for (Direction direction : Direction.values()) {
        GridPos next = current.step(direction);
        if (!steps.containsKey(next) && passable.test(next)) {
          steps.put(next, nextStep);
          queue.add(next);
        }
      }
    }
    return Collections.unmodifiableMap(steps);
  }

  /**
   * Shortest path to the nearest tile that satisfies {@code goal}, without the start tile. The path
   * is empty when start already satisfies it; the result is empty when no such tile can be reached.
   */
  public static Optional<List<GridPos>> path(
      GridPos start, Predicate<GridPos> goal, Predicate<GridPos> passable) {
    Map<GridPos, GridPos> cameFrom = new HashMap<>();
    Deque<GridPos> queue = new ArrayDeque<>();
    cameFrom.put(start, start);
    queue.add(start);
    while (!queue.isEmpty()) {
      GridPos current = queue.remove();
      if (goal.test(current)) {
        return Optional.of(trace(start, current, cameFrom));
      }
      for (Direction direction : Direction.values()) {
        GridPos next = current.step(direction);
        if (!cameFrom.containsKey(next) && passable.test(next)) {
          cameFrom.put(next, current);
          queue.add(next);
        }
      }
    }
    return Optional.empty();
  }

  private static List<GridPos> trace(GridPos start, GridPos end, Map<GridPos, GridPos> cameFrom) {
    LinkedList<GridPos> path = new LinkedList<>();
    for (GridPos at = end; !at.equals(start); at = cameFrom.get(at)) {
      path.addFirst(at);
    }
    return List.copyOf(path);
  }
}
