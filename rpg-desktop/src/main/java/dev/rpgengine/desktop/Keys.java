package dev.rpgengine.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import dev.rpgengine.core.grid.Direction;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.IntPredicate;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** The controls: arrows or WASD, Enter/Space to confirm, Escape/Backspace to cancel, I, F keys. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class Keys {

  static boolean confirm() {
    return pressed(Input.Keys.ENTER) || pressed(Input.Keys.SPACE);
  }

  static boolean confirmHeld() {
    return Gdx.input.isKeyPressed(Input.Keys.ENTER) || Gdx.input.isKeyPressed(Input.Keys.SPACE);
  }

  static boolean cancel() {
    return pressed(Input.Keys.ESCAPE) || pressed(Input.Keys.BACKSPACE);
  }

  static boolean endPhase() {
    return pressed(Input.Keys.TAB);
  }

  static Optional<Direction> directionPressed() {
    return direction(Gdx.input::isKeyJustPressed);
  }

  static Optional<Direction> directionHeld() {
    return direction(Gdx.input::isKeyPressed);
  }

  static boolean help() {
    return pressed(Input.Keys.F1);
  }

  static boolean arena() {
    return pressed(Input.Keys.F2);
  }

  static boolean party() {
    return pressed(Input.Keys.I);
  }

  static boolean skills() {
    return pressed(Input.Keys.K);
  }

  static boolean quests() {
    return pressed(Input.Keys.J);
  }

  static boolean worldMap() {
    return pressed(Input.Keys.M);
  }

  static boolean save() {
    return pressed(Input.Keys.F5);
  }

  static boolean load() {
    return pressed(Input.Keys.F9);
  }

  /** Moves a menu selection with up and down, wrapping around at the ends. */
  static int select(int current, int size) {
    int change = directionPressed().map(Direction::getDy).orElse(0);
    return Math.floorMod(current + change, size);
  }

  /** The same for a menu whose entries are an enum. */
  static <E extends Enum<E>> E select(E current) {
    E[] all = current.getDeclaringClass().getEnumConstants();
    return all[select(current.ordinal(), all.length)];
  }

  /** 1 for right, -1 for left, otherwise 0. */
  static int sideways() {
    return directionPressed().map(Direction::getDx).orElse(0);
  }

  private static boolean pressed(int key) {
    return Gdx.input.isKeyJustPressed(key);
  }

  private static Optional<Direction> direction(IntPredicate active) {
    return Arrays.stream(Direction.values())
        .filter(direction -> Arrays.stream(keysFor(direction)).anyMatch(active))
        .findFirst();
  }

  private static int[] keysFor(Direction direction) {
    return switch (direction) {
      case UP -> new int[] {Input.Keys.UP, Input.Keys.W};
      case RIGHT -> new int[] {Input.Keys.RIGHT, Input.Keys.D};
      case DOWN -> new int[] {Input.Keys.DOWN, Input.Keys.S};
      case LEFT -> new int[] {Input.Keys.LEFT, Input.Keys.A};
    };
  }
}
