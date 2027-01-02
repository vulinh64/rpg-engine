package dev.rpgengine.desktop;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.json.Json;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Landmark;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * Describes how map characters are drawn.
 *
 * @param image the sheet all tile numbers refer to
 * @param columns tiles per row of the sheet
 * @param themes theme to the style of each map character
 * @param landmarks the symbols on the map of the world
 */
@Builder
record TileSet(
    String image,
    int columns,
    int tileSize,
    Map<String, Map<String, Style>> themes,
    Map<Landmark.Kind, Symbol> landmarks) {

  /** What the {@code tiles} of a style mean. */
  enum Kind {
    /** Any of the tiles; repeat a number to make it more common. */
    PLAIN,
    /**
     * An area with soft edges: a 3x3 block from top left to bottom right, then the inner corners
     * top left, top right, bottom right, bottom left.
     */
    BLEND,
    /**
     * A building seen from the front: left, middle and right of the roof's top row, of its other
     * rows and of the wall, then a door and a window.
     */
    HOUSE,
    /** The top of a wall, then its front, which shows where the tile below is something else. */
    WALL
  }

  /**
   * @param ground a tile to draw underneath, or null
   * @param joins other map characters this one runs on into without an edge
   */
  @Builder
  record Style(Kind kind, Integer ground, String joins, List<Integer> tiles) {
    Style {
      joins = joins == null ? "" : joins;
      tiles = tiles == null ? Collections.emptyList() : List.copyOf(tiles);
    }
  }

  /**
   * A picture put together from several tiles.
   *
   * @param ground a tile to draw underneath each, or null
   * @param columns how many tiles are beside each other
   */
  @Builder
  record Symbol(Integer ground, int columns, List<Integer> tiles) {
    Symbol {
      tiles = tiles == null ? Collections.emptyList() : List.copyOf(tiles);
    }
  }

  TileSet {
    themes = themes == null ? Collections.emptyMap() : Map.copyOf(themes);
    landmarks = landmarks == null ? Collections.emptyMap() : Map.copyOf(landmarks);
  }

  static TileSet load(InputStream json) throws IOException {
    return Json.read(() -> Json.builder().build().readValue(json, TileSet.class));
  }

  /** The places on the maps that can't be drawn, one line for each kind. */
  List<String> problems(GameContent content) {
    List<String> problems = new ArrayList<>();
    for (GameMap map :
        Stream.concat(content.maps().stream(), Stream.ofNullable(content.world())).toList()) {
      Map<String, Style> theme = map.theme() == null ? null : themes.get(map.theme());
      if (theme == null) {
        problems.add(
            "map %s: unknown theme %s, there are %s"
                .formatted(map.id(), map.theme(), String.join(", ", new TreeSet<>(themes.keySet()))));
      } else {
        map.rows().stream()
            .flatMapToInt(String::chars)
            .distinct()
            .mapToObj(Character::toString)
            .filter(tile -> !theme.containsKey(tile))
            .forEach(
                tile ->
                    problems.add(
                        "map %s: the theme %s has no tile \"%s\""
                            .formatted(map.id(), map.theme(), tile)));
      }
    }
    return problems;
  }

  Style style(GameMap map, char tile) {
    Style style =
        themes.getOrDefault(map.theme(), Collections.emptyMap()).get(String.valueOf(tile));
    if (style == null) {
      throw new IllegalArgumentException("Map " + map.id() + " has no style for '" + tile + "'");
    }
    return style;
  }
}
