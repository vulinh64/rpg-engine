package dev.rpgengine.editor;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.Growth;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.rules.StatCurve;
import dev.rpgengine.core.rules.UnitDefinition;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;

/** The heroes or the monsters. */
@RequiredArgsConstructor
final class UnitSection implements Section<UnitDefinition> {

  private final boolean heroes;

  @Override
  public String noun() {
    return heroes ? "hero" : "monster";
  }

  @Override
  public List<UnitDefinition> entries(GameContent content) {
    return heroes ? content.heroes() : content.monsters();
  }

  @Override
  public GameContent with(GameContent content, List<UnitDefinition> entries) {
    return heroes
        ? content.toBuilder().heroes(entries).build()
        : content.toBuilder().monsters(entries).build();
  }

  @Override
  public String id(UnitDefinition unit) {
    return unit.id();
  }

  @Override
  public String name(UnitDefinition unit) {
    return unit.name();
  }

  @Override
  public String summary(UnitDefinition unit) {
    return heroes
        ? Labels.of(unit.resourceSource())
        : "%d XP, %d money".formatted(unit.experience(), unit.money());
  }

  @Override
  public UnitDefinition create(String id, String name) {
    StatCurve curve = StatCurve.builder().start(5).target(22).curve(100).build();
    UnitDefinition.UnitDefinitionBuilder unit =
        UnitDefinition.builder()
            .id(id)
            .name(name)
            .growth(
                Growth.builder()
                    .strength(curve)
                    .intelligence(curve)
                    .vitality(curve)
                    .speed(curve)
                    .build())
            .weaponPower(15)
            .attackRange(1)
            .accuracy(85)
            .evasion(5)
            .critChance(5)
            .critBonus(50);
    return heroes
        ? unit.resourceSource(ResourceSource.SLAYING).properties(Set.of(Property.HERO)).build()
        : unit.experience(15).slayReward(6).money(12).build();
  }

  @Override
  public UnitDefinition copy(UnitDefinition unit, String id, String name) {
    return unit.toBuilder().id(id).name(name).build();
  }

  /** Heroes and monsters share their ids. */
  @Override
  public Set<String> usedIds(GameContent content) {
    return content.units().stream().map(UnitDefinition::id).collect(Collectors.toSet());
  }
}
