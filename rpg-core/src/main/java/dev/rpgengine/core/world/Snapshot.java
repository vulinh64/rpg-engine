package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.rules.StatusDefinition;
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
        .items(state.getInventory().contents())
        .money(state.getMoney())
        .build();
  }

  static GameState restore(GameContent content, SaveGame save) throws SaveException {
    require(
        save.version() == SaveGame.FORMAT,
        "The save has format " + save.version() + ", this game needs " + SaveGame.FORMAT);
    require(save.facing() != null, "The save has no facing");
    Place saved = Place.builder().map(save.map()).pos(save.pos()).build();
    Place place = save.map() == null ? saved : content.movedMaps().getOrDefault(save.map(), saved);
    require(
        content.maps().stream().anyMatch(map -> map.id().equals(place.map())),
        "There is no map " + place.map());
    require(
        place.pos() != null
            && content.maps().stream()
                .anyMatch(map -> map.id().equals(place.map()) && map.walkable(place.pos())),
        "The party can't stand on map " + place.map() + " at " + place.pos());

    GameState state = new GameState(party(content, save.party()), place.map(), place.pos());
    Map<String, ItemDefinition> items = content.itemsById();
    for (Map.Entry<String, Integer> entry : save.items().entrySet()) {
      require(items.containsKey(entry.getKey()), "Unknown item " + entry.getKey());
      require(entry.getValue() > 0, "Impossible number of " + entry.getKey());
      state.getInventory().add(entry.getKey(), entry.getValue());
    }
    require(save.money() >= 0, "The save has negative money");
    state.addMoney(save.money());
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
        .equipment(
            member.equipment().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().id())))
        .boosts(member.getBoosts())
        .skills(member.skillLevels())
        .skillPoints(member.getSkillPoints())
        .taught(member.taught())
        .effect(member.getEffect() == null ? null : member.getEffect().id())
        .effectSteps(member.getEffectSteps())
        .ailments(
            member.ailments().stream().map(StatusDefinition::id).collect(Collectors.toSet()))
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
      require(
          member.skillPoints() == null || member.skillPoints() >= 0,
          member.unit() + " has negative skill points");
      for (Map.Entry<EquipmentSlot, String> worn : member.equipment().entrySet()) {
        ItemDefinition item = content.itemsById().get(worn.getValue());
        require(
            item != null && item.fits(worn.getKey()) && item.fits(member.unit()),
            member.unit() + " can't wear " + worn.getValue() + " as " + worn.getKey());
      }
    }
    return saved.stream()
        .map(
            member ->
                new PartyMember(
                    units.get(member.unit()),
                    member,
                    member.equipment().entrySet().stream()
                        .collect(
                            Collectors.toMap(
                                Map.Entry::getKey,
                                worn -> content.itemsById().get(worn.getValue()))),
                    member.effect() == null ? null : content.statusesById().get(member.effect()),
                    content.statuses().stream()
                        .filter(status -> member.ailments().contains(status.id()))
                        .toList(),
                    content.skillsById(),
                    content.ultimateSkill(),
                    content.levelCap(),
                    content.skillPoints()))
        .toList();
  }

  private static void require(boolean valid, String problem) throws SaveException {
    if (!valid) {
      throw new SaveException(problem);
    }
  }
}
