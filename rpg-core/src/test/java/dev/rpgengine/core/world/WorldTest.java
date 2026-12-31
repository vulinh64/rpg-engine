package dev.rpgengine.core.world;

import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.content;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorldTest {

  private static final List<String> OPEN = List.of("........", "........", "........");

  @Test
  void charactersBlockTheWayAndCanBeFaced() {
    Npc npc = Npc.builder().id("n").name("N").pos(GridPos.of(1, 0)).build();
    World world = World.newGame(content(OPEN, List.of(npc), List.of()), UNLUCKY);

    assertFalse(world.step(Direction.RIGHT));

    assertEquals(npc, world.facedNpc().orElseThrow());
  }

  @Test
  void encountersListJoinedGroupsOnce() {
    var content =
        content(OPEN, List.of(), List.of(group("a", 1, 2), group("b", 3, 2), group("c", 7, 2)));

    List<Encounter> encounters = Encounter.all(content);

    assertEquals(List.of("a", "c"), encounters.stream().map(Encounter::id).toList());
    assertEquals(List.of("foe", "foe"), encounters.getFirst().units());
  }

  @Test
  void theArenaUsesTheChosenLevelsAndLeavesOutTheMapsOwnEnemies() {
    var content =
        content(OPEN, List.of(), List.of(group("a", 6, 1), group("b", 1, 1)));
    Arena arena =
        Arena.prepare(
            content,
            Arena.Setup.builder()
                .map("m")
                .partyLevel(4)
                .enemyLevel(1)
                .units(List.of("foe", "foe"))
                .build(),
            UNLUCKY);
    Battle battle = arena.startBattle();

    assertEquals(2, battle.living(Team.ENEMIES).size());
    assertTrue(arena.world().enemies().isEmpty());
    assertEquals(4, arena.world().getState().getParty().getFirst().getLevel());
    assertEquals(
        5, arena.enemies().pos().distanceTo(arena.world().getState().getPosition()));
  }

  @Test
  void nearbyGroupsJoinButDistantOnesStayAway() {
    World world =
        World.newGame(
            content(OPEN, List.of(), List.of(group("a", 3, 3), group("b", 5, 3), group("c", 7, 3))),
            UNLUCKY);

    assertEquals(
        List.of("a", "b"), world.attackers().stream().map(EnemyGroup::id).toList());
  }

  @Test
  void wallsKeepEnemiesAway() {
    World world =
        World.newGame(
            content(List.of("..#.", "..#.", "..#."), List.of(), List.of(group("a", 3, 5))),
            UNLUCKY);

    assertTrue(world.attackers().isEmpty());
  }

  @Test
  void aWonBattleRemovesTheGroupAndLevelsTheParty() {
    World world =
        World.newGame(content(OPEN, List.of(), List.of(group("a", 3, 3))), UNLUCKY);
    List<EnemyGroup> attackers = world.attackers();
    Battle battle = world.startBattle(attackers);
    var hero = battle.living(Team.HEROES).getFirst();
    var foe = battle.living(Team.ENEMIES).getFirst();

    battle.move(hero, GridPos.of(2, 0));
    // The only roll that matters is the hit; attack from behind so it is certain.
    battle.endPhase();
    battle.face(foe, Direction.RIGHT);
    battle.endPhase();
    while (foe.isAlive()) {
      battle.attack(hero, foe);
      if (foe.isAlive()) {
        battle.endPhase();
        battle.endPhase();
      }
    }
    Rewards rewards = world.finishBattle(battle, attackers);

    assertEquals(20, rewards.experience());
    assertEquals(List.of("drainer", "slayer"), rewards.levelUps());
    assertTrue(world.enemies().isEmpty());
  }

  private static EnemyGroup group(String id, int x, int radius) {
    return EnemyGroup.builder()
        .id(id)
        .pos(GridPos.of(x, 0))
        .aggroRadius(radius)
        .level(1)
        .units(List.of("foe"))
        .build();
  }
}
