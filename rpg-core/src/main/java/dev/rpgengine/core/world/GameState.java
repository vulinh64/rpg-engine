package dev.rpgengine.core.world;

import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

/** Everything that changes while playing. A new game is a new instance, so nothing leaks over. */
@Getter
@Setter(AccessLevel.PACKAGE)
public final class GameState {

  /** Variable the engine raises for every character the party kills; scripts can react to it. */
  public static final String NOTORIETY = "notoriety";

  @Getter(AccessLevel.NONE)
  private final Set<String> switches = new HashSet<>();

  @Getter(AccessLevel.NONE)
  private final Map<String, Integer> variables = new HashMap<>();

  private final List<PartyMember> party;
  private String mapId;
  private GridPos position;
  private Direction facing = Direction.DOWN;

  public GameState(List<PartyMember> party, String mapId, GridPos position) {
    this.party = List.copyOf(party);
    this.mapId = mapId;
    this.position = position;
  }

  public boolean isOn(String name) {
    return switches.contains(name);
  }

  public int variable(String name) {
    return variables.getOrDefault(name, 0);
  }

  public void setSwitch(String name, boolean on) {
    if (on) {
      switches.add(name);
    } else {
      switches.remove(name);
    }
  }

  public void addVariable(String name, int amount) {
    variables.merge(name, amount, Integer::sum);
  }

  Set<String> switches() {
    return Collections.unmodifiableSet(switches);
  }

  Map<String, Integer> variables() {
    return Collections.unmodifiableMap(variables);
  }
}
