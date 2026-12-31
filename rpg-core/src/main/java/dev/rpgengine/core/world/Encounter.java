package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * Enemy groups of a map that fight together.
 *
 * @param id the first group's id
 * @param level the highest level among the groups
 */
@Builder
public record Encounter(String id, String map, int level, List<String> units) {

  public Encounter {
    units = units == null ? Collections.emptyList() : List.copyOf(units);
  }

  /** Every encounter in the game data, in map order. */
  public static List<Encounter> all(GameContent content) {
    // Groups that join each other form the same list, which must count only once.
    Map<List<EnemyGroup>, String> mapOf = new LinkedHashMap<>();
    for (GameMap map : content.maps()) {
      map.enemies().forEach(group -> mapOf.putIfAbsent(group.joinedBy(map.enemies()), map.id()));
    }
    return mapOf.entrySet().stream().map(entry -> of(entry.getKey(), entry.getValue())).toList();
  }

  private static Encounter of(List<EnemyGroup> groups, String map) {
    return builder()
        .id(groups.getFirst().id())
        .map(map)
        .level(groups.stream().mapToInt(EnemyGroup::level).max().orElseThrow())
        .units(groups.stream().flatMap(group -> group.units().stream()).toList())
        .build();
  }
}
