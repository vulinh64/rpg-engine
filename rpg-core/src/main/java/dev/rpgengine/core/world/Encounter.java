package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/** An enemy group and the map it is on. */
@Builder
public record Encounter(String id, String map, int level, List<String> units) {

  public Encounter {
    units = units == null ? Collections.emptyList() : List.copyOf(units);
  }

  /** Every encounter in the game data, in map order. */
  public static List<Encounter> all(GameContent content) {
    return content.maps().stream()
        .flatMap(map -> map.enemies().stream().map(group -> of(group, map.id())))
        .toList();
  }

  private static Encounter of(EnemyGroup group, String map) {
    return builder().id(group.id()).map(map).level(group.level()).units(group.units()).build();
  }
}
