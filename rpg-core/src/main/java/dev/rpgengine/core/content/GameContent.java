package dev.rpgengine.core.content;

import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ShopDefinition;
import dev.rpgengine.core.quest.QuestDefinition;
import dev.rpgengine.core.rules.ExperienceCurve;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillPoints;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Place;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * All the data of one game. The engine itself contains no story, units or maps.
 *
 * @param ultimateSkill id of the only skill that may do {@link Element#OMNI} damage, or null. Only
 *     heroes can have it, and only the script command {@code teach} gives it to them
 * @param movedMaps ids of maps that no longer exist, and where saves made there continue
 * @param world the map of the world with the {@link GameMap#landmark landmarks}, which is only
 *     looked at; null if there is none
 */
@Builder(toBuilder = true)
public record GameContent(
    String title,
    String currency,
    int levelCap,
    ExperienceCurve experience,
    SkillPoints skillPoints,
    Start start,
    List<StatusDefinition> statuses,
    List<SkillDefinition> skills,
    String ultimateSkill,
    List<ItemDefinition> items,
    List<UnitDefinition> heroes,
    List<UnitDefinition> monsters,
    List<GameMap> maps,
    List<QuestDefinition> quests,
    List<ShopDefinition> shops,
    Map<String, Place> movedMaps,
    GameMap world) {

  /**
   * @param items what the party carries at the start, by id
   */
  @Builder
  public record Start(
      String map,
      GridPos pos,
      int level,
      List<String> party,
      Map<String, Integer> items,
      int money) {
    public Start {
      party = party == null ? Collections.emptyList() : List.copyOf(party);
      items = items == null ? Collections.emptyMap() : Map.copyOf(items);
    }
  }

  private static final String DEFAULT_CURRENCY = "Coins";
  private static final String WORLD_ID = "world";

  public GameContent {
    currency = currency == null ? DEFAULT_CURRENCY : currency;
    skillPoints = skillPoints == null ? SkillPoints.DEFAULT : skillPoints;
    statuses = statuses == null ? Collections.emptyList() : List.copyOf(statuses);
    skills = skills == null ? Collections.emptyList() : List.copyOf(skills);
    items = items == null ? Collections.emptyList() : List.copyOf(items);
    heroes = heroes == null ? Collections.emptyList() : List.copyOf(heroes);
    monsters = monsters == null ? Collections.emptyList() : List.copyOf(monsters);
    maps = maps == null ? Collections.emptyList() : List.copyOf(maps);
    quests = quests == null ? Collections.emptyList() : List.copyOf(quests);
    shops = shops == null ? Collections.emptyList() : List.copyOf(shops);
    movedMaps = movedMaps == null ? Collections.emptyMap() : Map.copyOf(movedMaps);
    world = world == null ? null : world.toBuilder().id(WORLD_ID).build();
  }

  /** Heroes and monsters. */
  public List<UnitDefinition> units() {
    return Stream.concat(heroes.stream(), monsters.stream()).toList();
  }

  public UnitDefinition unit(String id) {
    return find(units(), UnitDefinition::id, id);
  }

  public GameMap map(String id) {
    return find(maps, GameMap::id, id);
  }

  public QuestDefinition quest(String id) {
    return find(quests, QuestDefinition::id, id);
  }

  public ShopDefinition shop(String id) {
    return find(shops, ShopDefinition::id, id);
  }

  public Map<String, StatusDefinition> statusesById() {
    return statuses.stream()
        .collect(Collectors.toUnmodifiableMap(StatusDefinition::id, Function.identity()));
  }

  public Map<String, SkillDefinition> skillsById() {
    return skills.stream()
        .collect(Collectors.toUnmodifiableMap(SkillDefinition::id, Function.identity()));
  }

  public Map<String, ItemDefinition> itemsById() {
    return items.stream()
        .collect(Collectors.toUnmodifiableMap(ItemDefinition::id, Function.identity()));
  }

  private static <T> T find(List<T> all, Function<T, String> idOf, String id) {
    return all.stream()
        .filter(item -> idOf.apply(item).equals(id))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Unknown id: " + id));
  }
}
