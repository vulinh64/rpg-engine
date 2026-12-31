package dev.rpgengine.core.world;

import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.content;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.save.SaveException;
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
  void theMerchantCanBeFacedAcrossTheCounter() {
    Npc npc = Npc.builder().id("n").name("N").pos(GridPos.of(2, 0)).build();
    var content = content(List.of(".=.", "..."), List.of(npc), List.of());
    GameMap plain = content.maps().getFirst();

    World withCounter = worldOn(plain.toBuilder().solid("=").counters("=").build());
    World withWall = worldOn(plain.toBuilder().solid("=").build());
    withCounter.step(Direction.RIGHT);
    withWall.step(Direction.RIGHT);

    assertEquals(npc, withCounter.facedNpc().orElseThrow());
    assertTrue(withWall.facedNpc().isEmpty());
  }

  @Test
  void anExitLeadsToTheOtherMap() {
    Exit door =
        Exit.builder()
            .pos(GridPos.of(1, 0))
            .map("m")
            .to(GridPos.of(5, 2))
            .facing(Direction.UP)
            .build();
    GameMap map =
        content(OPEN, List.of(), List.of()).maps().getFirst().toBuilder()
            .exits(List.of(door))
            .build();
    World world = worldOn(map);

    assertFalse(world.takeExit());
    world.step(Direction.RIGHT);
    assertTrue(world.takeExit());

    assertEquals(GridPos.of(5, 2), world.getState().getPosition());
    assertEquals(Direction.UP, world.getState().getFacing());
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
  void onlyTheNearestGroupFights() {
    World world =
        World.newGame(
            content(OPEN, List.of(), List.of(group("a", 4, 5), group("b", 3, 5))),
            UNLUCKY);

    EnemyGroup attacker = world.attacker().orElseThrow();
    Battle battle = world.startBattle(attacker);

    assertEquals("b", attacker.id());
    assertEquals(
        List.of("b#1"), battle.living(Team.ENEMIES).stream().map(Combatant::getId).toList());
  }

  @Test
  void aGroupThatStaysOutBlocksNoTile() {
    World world =
        World.newGame(
            content(OPEN, List.of(), List.of(group("a", 3, 5), group("b", 2, 1))), UNLUCKY);
    Battle battle = world.startBattle(group("a", 3, 5));

    assertTrue(
        battle.reachable(battle.living(Team.HEROES).getFirst()).contains(GridPos.of(2, 0)));
  }

  @Test
  void wallsKeepEnemiesAway() {
    World world =
        World.newGame(
            content(List.of("..#.", "..#.", "..#."), List.of(), List.of(group("a", 3, 5))),
            UNLUCKY);

    assertTrue(world.attacker().isEmpty());
  }

  @Test
  void escapingLeadsBackOutOfReach() {
    World world =
        World.newGame(content(OPEN, List.of(), List.of(group("a", 5, 3))), UNLUCKY);
    while (world.attacker().isEmpty()) {
      assertTrue(world.step(Direction.RIGHT));
    }
    GridPos attacked = world.getState().getPosition();
    EnemyGroup attacker = world.attacker().orElseThrow();

    world.escape(world.startBattle(attacker), attacker);

    assertEquals(attacked.step(Direction.LEFT), world.getState().getPosition());
    assertTrue(world.attacker().isEmpty());
    assertEquals(List.of(attacker), world.enemies());
  }

  @Test
  void someBattlesHaveToBeFoughtToTheEnd() {
    EnemyGroup boss =
        EnemyGroup.builder()
            .id("boss")
            .pos(GridPos.of(4, 0))
            .aggroRadius(5)
            .level(1)
            .units(List.of("foe"))
            .inescapable(true)
            .build();
    World world = World.newGame(content(OPEN, List.of(), List.of(boss)), UNLUCKY);
    world.step(Direction.RIGHT);
    Battle battle = world.startBattle(boss);

    assertFalse(world.canEscape(boss));
    assertThrows(IllegalStateException.class, () -> world.escape(battle, boss));
  }

  @Test
  void aWonBattleRemovesTheGroupAndLevelsTheParty() {
    World world =
        World.newGame(content(OPEN, List.of(), List.of(group("a", 3, 3))), UNLUCKY);
    EnemyGroup attacker = world.attacker().orElseThrow();
    Battle battle = world.startBattle(attacker);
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
    Rewards rewards = world.finishBattle(battle, attacker);

    assertEquals(20, rewards.experience());
    assertEquals(
        List.of("drainer", "slayer"), rewards.levelUps().stream().map(LevelUp::name).toList());
    assertEquals(1, rewards.levelUps().getFirst().skillPoints());
    assertTrue(world.enemies().isEmpty());
  }

  @Test
  void beatenGroupsReturnWithThePartyButBossesDont() throws SaveException {
    EnemyGroup pack = group("pack", 3, 1);
    EnemyGroup boss =
        EnemyGroup.builder()
            .id("boss")
            .pos(GridPos.of(5, 0))
            .units(List.of("foe"))
            .once(true)
            .build();
    GameMap map = content(OPEN, List.of(), List.of(pack, boss)).maps().getFirst();
    GameMap other = map.toBuilder().id("other").enemies(List.of()).build();
    World world = worldOn(List.of(map, other));
    GameState state = world.getState();
    state.setSwitch("robbed:pack#1", true);
    World.remove(pack, state);
    World.remove(boss, state);

    world.warp("m", GridPos.of(0, 1));
    assertEquals(List.of(), world.enemies());
    World loaded = World.restore(world.getContent(), world.save(), UNLUCKY);
    assertEquals(List.of(), loaded.enemies());
    world.warp("other", GridPos.of(0, 0));
    world.warp("m", GridPos.of(0, 0));

    assertEquals(List.of(pack), world.enemies());
    assertTrue(state.isOn("defeated:pack"));
    assertFalse(state.isOn("robbed:pack#1"));
  }

  @Test
  void aGroupThatWasOnlyRobbedStaysRobbed() {
    EnemyGroup pack = group("pack", 3, 1);
    GameMap map = content(OPEN, List.of(), List.of(pack)).maps().getFirst();
    World world = worldOn(List.of(map, map.toBuilder().id("other").build()));
    world.getState().setSwitch("robbed:pack#1", true);

    world.warp("other", GridPos.of(0, 0));
    world.warp("m", GridPos.of(0, 0));

    assertTrue(world.getState().isOn("robbed:pack#1"));
  }

  @Test
  void higherLevelsAreWorthMore() {
    assertEquals(20, Stats.reward(20, 1));
    assertEquals(38, Stats.reward(20, 10));
    assertEquals(78, Stats.reward(20, 30));
    assertEquals(20, Stats.money(20, 1));
    assertEquals(218, Stats.money(20, 10));
    assertEquals(1818, Stats.money(20, 30));
  }

  private static World worldOn(GameMap map) {
    return worldOn(List.of(map));
  }

  private static World worldOn(List<GameMap> maps) {
    return World.newGame(
        content(OPEN, List.of(), List.of()).toBuilder().maps(maps).build(), UNLUCKY);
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
