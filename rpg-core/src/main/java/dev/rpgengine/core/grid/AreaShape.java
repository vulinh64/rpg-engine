package dev.rpgengine.core.grid;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The tiles an effect covers. Every shape covers the aimed tile, and its smallest size only that. */
@Getter
@RequiredArgsConstructor
public enum AreaShape {
  /** Only the aimed tile. */
  SINGLE(0, 0),
  /**
   * A square; the size is the length of its sides. Three by three is centred on the aimed tile. Even
   * ones reach one tile further away from the caster than towards it.
   */
  BOX(1, 4),
  /** Every tile within that many four-way steps of the aimed one. */
  CROSS(0, 4),
  /** A straight line of that many tiles, from the aimed one on away from the caster. */
  LINE(1, 5),
  /** That many tiles side by side, centred on the aimed one and across the caster's view. */
  ROW(1, 5);

  private final int smallest;
  private final int largest;

  public Set<GridPos> tiles(GridPos caster, GridPos aim, int size) {
    return switch (this) {
      case SINGLE -> Set.of(aim);
      case BOX -> box(caster, aim, size);
      case CROSS ->
          square(aim.x() - size, aim.y() - size, 2 * size + 1)
              .filter(pos -> pos.distanceTo(aim) <= size)
              .collect(Collectors.toUnmodifiableSet());
      case LINE -> {
        Direction direction = Direction.towards(caster, aim);
        yield Stream.iterate(aim, pos -> pos.step(direction))
            .limit(size)
            .collect(Collectors.toUnmodifiableSet());
      }
      case ROW -> {
        Direction side = Direction.towards(caster, aim).clockwise();
        yield IntStream.range(0, size)
            .map(i -> i - (size - 1) / 2)
            .mapToObj(i -> GridPos.of(aim.x() + i * side.getDx(), aim.y() + i * side.getDy()))
            .collect(Collectors.toUnmodifiableSet());
      }
    };
  }

  private static Set<GridPos> box(GridPos caster, GridPos aim, int size) {
    int left = aim.x() - (size - 1) / 2;
    int top = aim.y() - (size - 1) / 2;
    if (size % 2 == 0) {
      left = aim.x() < caster.x() ? aim.x() - size / 2 : left;
      top = aim.y() < caster.y() ? aim.y() - size / 2 : top;
    }
    return square(left, top, size).collect(Collectors.toUnmodifiableSet());
  }

  private static Stream<GridPos> square(int left, int top, int side) {
    return IntStream.range(0, side * side)
        .mapToObj(i -> GridPos.of(left + i % side, top + i / side));
  }
}
