package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.script.Command;
import java.util.List;

/** Fights for a ticket, against opponents the party picks, that bring more than others. */
public final class Colosseum {

  private static final String GROUP = "colosseum";

  private final GameContent content;
  private final GameState state;
  private final Command.Colosseum rules;

  Colosseum(GameContent content, GameState state, Command.Colosseum rules) {
    this.content = content;
    this.state = state;
    this.rules = rules;
  }

  public int ticket() {
    return rules.ticket();
  }

  public int mostUnits() {
    return rules.mostUnits();
  }

  /** Everything that can be fought here. */
  public List<UnitDefinition> opponents() {
    return content.monsters();
  }

  /** Opponents are never of a higher level than anyone in the party. */
  public int highestLevel() {
    return state.getParty().stream().mapToInt(PartyMember::getLevel).min().orElse(1);
  }

  /** The money a victory brings, with the extra but without the ticket taken off. */
  public int money(List<String> units, int level) {
    return group(units, level).money(definitions(units));
  }

  public int experience(List<String> units, int level) {
    return group(units, level).experience(definitions(units));
  }

  public boolean canEnter(List<String> units, int level) {
    return state.getMoney() >= ticket()
        && !units.isEmpty()
        && units.size() <= mostUnits()
        && level >= 1
        && level <= highestLevel();
  }

  /** Takes the ticket, restores the party and brings in the opponents. */
  public EnemyGroup enter(List<String> units, int level) {
    if (!canEnter(units, level)) {
      throw new IllegalArgumentException("Can't fight " + units + " at level " + level);
    }
    state.addMoney(-ticket());
    state.getParty().forEach(PartyMember::rest);
    return group(units, level);
  }

  private EnemyGroup group(List<String> units, int level) {
    return EnemyGroup.builder()
        .id(GROUP)
        .pos(rules.pos())
        .level(level)
        .units(units)
        .inescapable(true)
        .exhibition(true)
        .extraPercent(rules.extraPercent())
        .build();
  }

  private List<UnitDefinition> definitions(List<String> units) {
    return units.stream().map(content::unit).toList();
  }
}
