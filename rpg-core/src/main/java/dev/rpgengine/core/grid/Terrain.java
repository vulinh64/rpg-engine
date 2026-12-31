package dev.rpgengine.core.grid;

/** The part of a map that movement needs to know about. */
@FunctionalInterface
public interface Terrain {

  /** False for solid tiles and for anything outside the map. */
  boolean walkable(GridPos pos);
}
