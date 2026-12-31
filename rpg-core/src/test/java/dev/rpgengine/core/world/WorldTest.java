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
  void feedingIsSharedAndKillingHasConsequences() {
    Npc victim = Npc.builder().id("v").name("V").pos(GridPos.of(1, 0)).life(15).build();
    World world = World.newGame(content(OPEN, List.of(victim), List.of()), UNLUCKY);
    PartyMember feeder = world.getState().getParty().get(0);
    PartyMember slayer = world.getState().getParty().get(1);
    feeder.recover(65, 0);
    slayer.recover(65, 0);
    assertFalse(world.step(Direction.RIGHT));

    world.feedOn(victim).drain(10);
    assertEquals(10, feeder.getResource());
    assertEquals(0, slayer.getResource());
    assertEquals(0, world.getState().variable(GameState.NOTORIETY));

    // A later visit continues with the life that is left.
    Feeding second = world.feedOn(victim);
    assertEquals(5, second.lifeLeft());
    second.drain(100);

    assertEquals(15, feeder.getResource());
    assertEquals(15, slayer.getResource());
    assertEquals(1, world.getState().variable(GameState.NOTORIETY));
    assertTrue(world.npcs().isEmpty());
    assertTrue(world.step(Direction.RIGHT));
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
    assertEquals(List.of("feeder", "slayer"), rewards.levelUps());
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
