package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.save.SaveException;
import dev.rpgengine.core.save.SaveGame;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Turns a game state into a save and back, checking the save against the game data. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class Snapshot {

  static SaveGame of(GameState state) {
    return SaveGame.builder()
        .version(SaveGame.FORMAT)
        .map(state.getMapId())
        .pos(state.getPosition())
        .facing(state.getFacing())
        .party(state.getParty().stream().map(Snapshot::member).toList())
        .switches(state.switches())
        .variables(state.variables())
        .build();
  }

  static GameState restore(GameContent content, SaveGame save) throws SaveException {
    require(
        save.version() == SaveGame.FORMAT,
        "The save has format " + save.version() + ", this game needs " + SaveGame.FORMAT);
    require(save.facing() != null, "The save has no facing");
    require(
        save.pos() != null
            && content.maps().stream()
                .anyMatch(map -> map.id().equals(save.map()) && map.walkable(save.pos())),
        "The party can't stand on map " + save.map() + " at " + save.pos());

    GameState state = new GameState(party(content, save.party()), save.map(), save.pos());
    state.setFacing(save.facing());
    save.switches().forEach(name -> state.setSwitch(name, true));
    save.variables().forEach(state::addVariable);
    return state;
  }

  private static SaveGame.Member member(PartyMember member) {
    return SaveGame.Member.builder()
        .unit(member.getDefinition().id())
        .level(member.getLevel())
        .experience(member.getExperience())
        .health(member.getHealth())
        .resource(member.getResource())
        .build();
  }

  private static List<PartyMember> party(GameContent content, List<SaveGame.Member> saved)
      throws SaveException {
    require(!saved.isEmpty(), "The save has no party");
    Map<String, UnitDefinition> units =
        content.units().stream()
            .collect(Collectors.toMap(UnitDefinition::id, Function.identity()));
    Set<String> seen = new HashSet<>();
    for (SaveGame.Member member : saved) {
      require(units.containsKey(member.unit()), "Unknown hero " + member.unit());
      require(seen.add(member.unit()), member.unit() + " is in the party twice");
      require(
          member.level() >= 1 && member.level() <= content.levelCap(),
          member.unit() + " has impossible level " + member.level());
      require(member.experience() >= 0, member.unit() + " has negative experience");
    }
    return saved.stream()
        .map(member -> new PartyMember(units.get(member.unit()), member, content.levelCap()))
        .toList();
  }

  private static void require(boolean valid, String problem) throws SaveException {
    if (!valid) {
      throw new SaveException(problem);
    }
  }
}
