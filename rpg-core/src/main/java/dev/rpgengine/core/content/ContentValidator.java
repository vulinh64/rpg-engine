package dev.rpgengine.core.content;

import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.Loot;
import dev.rpgengine.core.item.ShopDefinition;
import dev.rpgengine.core.quest.QuestDefinition;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.Condition;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.Exit;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Npc;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Finds broken references and impossible positions, so they fail at startup and not mid-game. */
final class ContentValidator {

  private final GameContent content;
  private final Set<String> statuses;
  private final Set<String> skills;
  private final Set<String> items;
  private final Set<String> units;
  private final Set<String> quests;
  private final Set<String> shops;
  private final Map<String, GameMap> maps;
  private final List<String> problems = new ArrayList<>();

  private ContentValidator(GameContent content) {
    this.content = content;
    this.statuses = ids("status", content.statuses(), StatusDefinition::id);
    this.skills = ids("skill", content.skills(), SkillDefinition::id);
    this.items = ids("item", content.items(), ItemDefinition::id);
    this.units = ids("unit", content.units(), UnitDefinition::id);
    this.quests = ids("quest", content.quests(), QuestDefinition::id);
    this.shops = ids("shop", content.shops(), ShopDefinition::id);
    ids("map", content.maps(), GameMap::id);
    this.maps =
        content.maps().stream()
            .collect(Collectors.toMap(GameMap::id, map -> map, (first, _) -> first));
  }

  static List<String> problems(GameContent content) {
    ContentValidator validator = new ContentValidator(content);
    validator.checkStart();
    validator.checkRules();
    validator.checkItems();
    validator.checkMaps();
    validator.checkWorld();
    QuestCheck questCheck = new QuestCheck(content, validator.problems::add);
    content.quests().forEach(questCheck::quest);
    return List.copyOf(validator.problems);
  }

  private void checkStart() {
    require(content.levelCap() >= 1, "levelCap must be at least 1");
    require(content.experience() != null, "experience is missing");
    if (content.experience() != null) {
      require(
          content.experience().base() > 0 && content.experience().step() >= 0,
          "experience needs a positive base and no negative step");
    }
    GameContent.Start start = content.start();
    if (start == null) {
      problems.add("start is missing");
      return;
    }
    checkPosition("start", start.map(), start.pos());
    require(!start.party().isEmpty(), "start: the party is empty");
    require(
        new HashSet<>(start.party()).size() == start.party().size(),
        "start: a hero is in the party twice");
    known("start", "unit", units, start.party());
    known("start", "item", items, start.items().keySet());
    require(
        start.items().values().stream().allMatch(count -> count > 0),
        "start: an item needs a positive count");
  }

  private void checkRules() {
    AbilityCheck abilities = new AbilityCheck(content, statuses, problems::add);
    if (content.ultimateSkill() != null) {
      known("ultimateSkill", "skill", skills, List.of(content.ultimateSkill()));
    }
    content.skills().forEach(abilities::skill);
    content.statuses().forEach(abilities::status);
    content.items().forEach(abilities::item);
    content.units().forEach(abilities::unit);
    NumberCheck numbers = new NumberCheck(problems::add);
    content.statuses().forEach(numbers::status);
    content.units().forEach(numbers::unit);
    named("status", content.statuses(), StatusDefinition::id, StatusDefinition::name);
    named("skill", content.skills(), SkillDefinition::id, SkillDefinition::name);
    named("item", content.items(), ItemDefinition::id, ItemDefinition::name);
    named("unit", content.units(), UnitDefinition::id, UnitDefinition::name);
    for (UnitDefinition monster : content.monsters()) {
      require(
          !monster.is(Property.HERO), "unit " + monster.id() + ": only heroes can be HERO");
    }
    require(
        content.skillPoints().perLevel() >= 0 && content.skillPoints().strong() >= 0,
        "skillPoints can't be negative");
    for (UnitDefinition unit : content.units()) {
      String where = "unit " + unit.id();
      known(where, "status", statuses, unit.statusResistances().keySet());
      known(where, "item", items, unit.drops().stream().map(Loot::item).toList());
      if (unit.carries() != null) {
        known(where, "item", items, List.of(unit.carries().item()));
      }
      unit.equipment().forEach((slot, id) -> checkWorn(where, unit, slot, id));
    }
  }

  private void checkItems() {
    for (ItemDefinition item : content.items()) {
      known("item " + item.id(), "unit", units, item.users());
    }
    for (ShopDefinition shop : content.shops()) {
      String where = "shop " + shop.id();
      require(!shop.stock().isEmpty(), where + ": sells nothing");
      known(where, "item", items, shop.stock());
      content.items().stream()
          .filter(item -> shop.stock().contains(item.id()) && item.price() <= 0)
          .forEach(item -> problems.add(where + ": " + item.id() + " has no price"));
    }
  }

  private void checkWorn(String where, UnitDefinition unit, EquipmentSlot slot, String id) {
    known(where, "item", items, List.of(id));
    ItemDefinition item = content.itemsById().get(id);
    require(
        item == null || (item.fits(slot) && item.fits(unit.id())),
        where + ": can't wear " + id + " as " + slot);
  }

  private void checkMaps() {
    Set<String> entityIds = new HashSet<>();
    for (GameMap map : content.maps()) {
      String where = "map " + map.id();
      require(map.width() > 0, where + ": has no tiles");
      require(
          map.rows().stream().allMatch(row -> row.length() == map.width()),
          where + ": rows differ in length");
      checkExits(map);
      for (Npc npc : map.npcs()) {
        require(entityIds.add("npc " + npc.id()), "npc id used twice: " + npc.id());
        checkPosition("npc " + npc.id(), map.id(), npc.pos());
        npc.pages().forEach(page -> checkScript("npc " + npc.id(), map.id(), page.commands()));
        npc.pages().forEach(page -> checkCondition("npc " + npc.id(), page.when()));
      }
      for (EnemyGroup group : map.enemies()) {
        String groupName = "enemy group " + group.id();
        require(entityIds.add(groupName), "enemy group id used twice: " + group.id());
        checkPosition(groupName, map.id(), group.pos());
        require(!group.units().isEmpty(), groupName + ": has no units");
        known(groupName, "unit", units, group.units());
      }
    }
    content
        .movedMaps()
        .forEach(
            (id, place) -> {
              require(!maps.containsKey(id), "moved map " + id + " still exists");
              checkPosition("moved map " + id, place.map(), place.pos());
            });
  }

  private void checkExits(GameMap map) {
    for (Exit exit : map.exits()) {
      String where = "map " + map.id() + " exit " + exit.pos();
      checkPosition(where, map.id(), exit.pos());
      checkPosition(where, exit.map(), exit.to());
      // Otherwise the party would be sent on, or straight back, on arrival.
      GameMap target = exit.map() == null ? null : maps.get(exit.map());
      require(
          target == null
              || target.exits().stream().noneMatch(other -> other.pos().equals(exit.to())),
          where + ": leads onto another exit");
    }
  }

  private void checkWorld() {
    GameMap world = content.world();
    if (world != null) {
      require(
          world.width() > 0
              && world.rows().stream().allMatch(row -> row.length() == world.width()),
          "world: has no tiles, or rows that differ in length");
    }
    Map<GridPos, String> taken = new HashMap<>();
    for (GameMap map : content.maps()) {
      String where = "map " + map.id();
      if (map.within() != null) {
        GameMap outer = maps.get(map.within());
        require(
            outer != null && outer.landmark() != null && map.landmark() == null,
            where + ": within has to be another map with a landmark");
      }
      if (map.landmark() != null) {
        GridPos pos = map.landmark().pos();
        require(map.landmark().kind() != null, where + ": its landmark has no kind");
        require(
            world != null && pos != null && world.contains(pos),
            where + ": its landmark isn't on the map of the world");
        String other = taken.put(pos, map.id());
        require(other == null, where + ": its landmark is where that of " + other + " is");
      }
    }
  }

  private void checkScript(String where, String map, List<Command> commands) {
    for (Command command : commands) {
      switch (command) {
        case Command.Warp warp -> checkPosition(where + " warp", warp.map(), warp.pos());
        case Command.Choice choice -> {
          require(!choice.options().isEmpty(), where + ": a choice has no options");
          choice.options().forEach(option -> checkScript(where, map, option.then()));
          choice.options().forEach(option -> checkCondition(where, option.when()));
          require(
              choice.options().isEmpty()
                  || choice.options().stream().anyMatch(option -> option.when() == null),
              where + ": a choice needs an answer that is always there");
        }
        case Command.Branch branch -> {
          require(branch.when() != null, where + ": an if has no condition");
          checkCondition(where, branch.when());
          checkScript(where, map, branch.then());
          checkScript(where, map, branch.otherwise());
        }
        case Command.Colosseum fights -> {
          checkPosition(where + " colosseum", map, fights.pos());
          require(
              fights.ticket() >= 0 && fights.extraPercent() >= 0 && fights.mostUnits() > 0,
              where + ": a colosseum needs room for opponents and no negative numbers");
        }
        case Command.QuestOffer offer -> {
          known(where, "quest", quests, Collections.singleton(offer.quest()));
          require(
              offer.text() != null && offer.accept() != null && offer.decline() != null,
              where + ": a quest offer needs a text and both answers");
          checkScript(where, map, offer.then());
          checkScript(where, map, offer.otherwise());
        }
        case Command.QuestFinish finish ->
            known(where, "quest", quests, Collections.singleton(finish.quest()));
        case Command.QuestStart start ->
            known(where, "quest", quests, Collections.singleton(start.quest()));
        case Command.QuestDone _ -> {
          // Never comes from a file.
        }
        case Command.Give give -> {
          known(where, "item", items, Collections.singleton(give.item()));
          require(give.count() > 0, where + ": gives no " + give.item());
        }
        case Command.Pay pay -> require(pay.amount() > 0, where + ": a payment must be positive");
        case Command.Inn inn -> {
          require(
              inn.text() != null && inn.stay() != null && inn.leave() != null,
              where + ": an inn needs a text and both answers");
          require(
              inn.base() >= 0
                  && inn.perLevel() >= 0
                  && inn.perHealth() >= 0
                  && inn.perResource() >= 0
                  && inn.freeUntil() >= 0
                  && inn.ailment() >= 0,
              where + ": an inn has a negative price or level");
          checkScript(where, map, inn.then());
          checkScript(where, map, inn.otherwise());
        }
        case Command.Teach teach -> {
          known(where, "skill", skills, Collections.singleton(teach.skill()));
          if (teach.hero() != null) {
            known(where, "unit", units, List.of(teach.hero()));
          }
        }
        case Command.Shop shop ->
            known(where, "shop", shops, Collections.singleton(shop.shop()));
        case Command.Say _, Command.SetSwitch _, Command.AddVariable _, Command.Heal _ -> {
          // Nothing to look up.
        }
      }
    }
  }

  private void checkCondition(String where, Condition condition) {
    if (condition != null && condition.quest() != null) {
      known(where, "quest", quests, List.of(condition.quest()));
      require(condition.questIs() != null, where + ": what has quest " + condition.quest() + " to be?");
    }
  }

  private void checkPosition(String where, String mapId, GridPos pos) {
    GameMap map = mapId == null ? null : maps.get(mapId);
    if (map == null) {
      problems.add(where + ": unknown map " + mapId);
    } else {
      require(pos != null && map.contains(pos) && walkable(map, pos), where + ": blocked at " + pos);
    }
  }

  private void known(String where, String kind, Set<String> ids, Collection<String> used) {
    used.stream()
        .filter(id -> !ids.contains(id))
        .forEach(id -> problems.add(where + ": unknown " + kind + " " + id));
  }

  private void require(boolean valid, String problem) {
    if (!valid) {
      problems.add(problem);
    }
  }

  private <T> void named(
      String kind, List<T> entries, Function<T, String> idOf, Function<T, String> nameOf) {
    for (T entry : entries) {
      String name = nameOf.apply(entry);
      require(name != null && !name.isBlank(), kind + " " + idOf.apply(entry) + ": has no name");
    }
  }

  private <T> Set<String> ids(String kind, List<T> items, Function<T, String> idOf) {
    Set<String> seen = new HashSet<>();
    for (T item : items) {
      require(seen.add(idOf.apply(item)), kind + " id used twice: " + idOf.apply(item));
    }
    return seen;
  }

  /** Rows of different length are reported separately and must not break this check. */
  private static boolean walkable(GameMap map, GridPos pos) {
    return pos.x() < map.rows().get(pos.y()).length() && map.walkable(pos);
  }
}
