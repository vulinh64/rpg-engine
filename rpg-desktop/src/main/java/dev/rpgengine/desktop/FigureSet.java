package dev.rpgengine.desktop;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Map;
import lombok.Builder;

/**
 * Describes what units and characters look like.
 *
 * @param folder where the images are, ending in a slash
 * @param shadow the image drawn under every figure
 * @param impacts the image shown when an attack lands: four pictures of 32x32 in a row
 * @param looks unit or character id to look
 * @param fallback whose look those without one of their own get, such as a monster just invented
 */
@Builder
record FigureSet(
    String folder,
    String shadow,
    Map<Impact, String> impacts,
    Map<String, Look> looks,
    String fallback) {

  /**
   * @param image a sheet of 16x16 pictures. Its columns look down, up, left and right. Its first four
   *     rows are the walk, starting with standing still; a fifth row, if any, is the attack.
   * @param zoom screen pixels per image pixel, 2 by default
   */
  @Builder
  record Look(String image, Integer zoom) {
    Look {
      zoom = zoom == null ? DEFAULT_ZOOM : zoom;
    }
  }

  private static final int DEFAULT_ZOOM = 2;

  FigureSet {
    impacts = impacts == null ? Collections.emptyMap() : Map.copyOf(impacts);
    looks = looks == null ? Collections.emptyMap() : Map.copyOf(looks);
  }

  static FigureSet load(InputStream json) throws IOException {
    return JsonMapper.builder()
        .enable(JsonParser.Feature.ALLOW_COMMENTS)
        .build()
        .readValue(json, FigureSet.class);
  }

  Look look(String id) {
    Look look = looks.getOrDefault(id, looks.get(fallback));
    if (look == null) {
      throw new IllegalArgumentException("No look for " + id);
    }
    return look;
  }
}
