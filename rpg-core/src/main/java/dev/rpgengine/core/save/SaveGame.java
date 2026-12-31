package dev.rpgengine.core.save;

import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;

/**
 * Everything needed to continue a game, as it is written to disk. Units and maps are stored by id,
 * so a save picks up changes to the game data.
 *
 * @param version the format; raise {@link #FORMAT} when older saves can't be read any more
 */
@Builder
public record SaveGame(
    int version,
    String map,
    GridPos pos,
    Direction facing,
    List<Member> party,
    Set<String> switches,
    Map<String, Integer> variables) {

  @Builder
  public record Member(String unit, int level, int experience, int health, int resource) {}

  public static final int FORMAT = 1;

  public SaveGame {
    party = party == null ? Collections.emptyList() : List.copyOf(party);
    switches = switches == null ? Collections.emptySet() : Set.copyOf(switches);
    variables = variables == null ? Collections.emptyMap() : Map.copyOf(variables);
  }
}
