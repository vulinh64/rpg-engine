package dev.rpgengine.core;

import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.ExperienceCurve;
import dev.rpgengine.core.rules.Growth;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.rules.StatCurve;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Npc;
import java.util.List;

/** Small shared test data: every stat is 5, so units have 65 health, 55 resource and move 3. */
public final class Fixtures {

  /** Rolls succeed only when they are certain. */
  public static final Dice UNLUCKY = percent -> percent >= 100;

  /** Rolls succeed whenever they are possible. */
  public static final Dice LUCKY = percent -> percent > 0;

  private Fixtures() {}

  public static UnitDefinition.UnitDefinitionBuilder unit(String id) {
    StatCurve five = StatCurve.builder().start(5).target(5).curve(100).build();
    return UnitDefinition.builder()
        .id(id)
        .name(id)
        .growth(Growth.builder().strength(five).spirit(five).vitality(five).speed(five).build())
        .weaponPower(10)
        .attackRange(1)
        .accuracy(80)
        .evasion(10)
        .experience(20)
        .slayReward(7)
        .drainable(true);
  }

  public static Combatant fighter(
      UnitDefinition definition, Team team, int x, int y, Direction facing) {
    return Combatant.builder()
        .id(definition.id())
        .definition(definition)
        .team(team)
        .stats(definition.growth().at(1, 10))
        .position(GridPos.of(x, y))
        .facing(facing)
        .build();
  }

  public static GameContent content(List<String> rows, List<Npc> npcs, List<EnemyGroup> enemies) {
    return GameContent.builder()
        .levelCap(10)
        .experience(ExperienceCurve.builder().base(10).step(10).build())
        .start(
            GameContent.Start.builder()
                .map("m")
                .pos(GridPos.of(0, 0))
                .level(1)
                .party(List.of("drainer", "slayer"))
                .build())
        .units(
            List.of(
                unit("drainer").resourceSource(ResourceSource.DRAINING).build(),
                unit("slayer").resourceSource(ResourceSource.SLAYING).build(),
                unit("foe").build()))
        .maps(
            List.of(
                GameMap.builder().id("m").rows(rows).solid("#").npcs(npcs).enemies(enemies).build()))
        .build();
  }
}
