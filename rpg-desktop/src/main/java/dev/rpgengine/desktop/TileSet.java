package dev.rpgengine.desktop;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * Describes how map characters are drawn.
 *
 * @param image the sheet all tile numbers refer to
 * @param columns tiles per row of the sheet
 * @param maps map id to theme
 * @param themes theme to the style of each map character
 */
@Builder
record TileSet(
    String image,
    int columns,
    int tileSize,
    Map<String, String> maps,
    Map<String, Map<String, Style>> themes) {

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

  TileSet {
    maps = maps == null ? Collections.emptyMap() : Map.copyOf(maps);
    themes = themes == null ? Collections.emptyMap() : Map.copyOf(themes);
  }

  static TileSet load(InputStream json) throws IOException {
    return JsonMapper.builder()
        .enable(JsonParser.Feature.ALLOW_COMMENTS)
        .build()
        .readValue(json, TileSet.class);
  }

  Style style(String map, char tile) {
    Style style =
        themes.getOrDefault(maps.get(map), Collections.emptyMap()).get(String.valueOf(tile));
    if (style == null) {
      throw new IllegalArgumentException("Map " + map + " has no style for '" + tile + "'");
    }
    return style;
  }
}
