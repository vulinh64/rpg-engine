package dev.rpgengine.core.battle;

import static dev.rpgengine.core.Fixtures.LUCKY;
import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.fighter;
import static dev.rpgengine.core.Fixtures.unit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.battle.BattleEvent.Type;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Terrain;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.rules.Skill;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.StatusDefinition;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BattleTest {

  private static final Terrain OPEN =
      pos -> pos.x() >= 0 && pos.y() >= 0 && pos.x() < 10 && pos.y() < 10;
  private static final StatusDefinition POISON =
      StatusDefinition.builder().id("poison").name("Poison").turns(2).healthPercentPerTurn(-10).build();
  private static final StatusDefinition STUN =
      StatusDefinition.builder().id("stun").name("Stun").turns(1).preventsAction(true).build();
  private static final Skill BITE =
      Skill.builder()
          .id("bite")
          .name("Bite")
          .level(1)
          .target(SkillTarget.ENEMY)
          .cost(5)
          .range(1)
          .damage(Map.of(Element.ICE, 20))
          .drainPercent(50)
          .build();

  @ParameterizedTest
  @CsvSource({
    "5,4,FRONT", "4,4,FRONT", "6,3,FRONT", "4,5,SIDE", "7,6,SIDE", "5,6,BACK", "6,6,BACK", "4,7,BACK"
  })
  void angleDependsOnWhereTheTargetLooks(int x, int y, AttackAngle expected) {
    assertEquals(expected, AttackAngle.of(GridPos.of(x, y), GridPos.of(5, 5), Direction.UP));
  }

  @ParameterizedTest
  @CsvSource({"RIGHT,HIT", "UP,MISSED", "LEFT,MISSED"})
  void onlyAttacksFromBehindIgnoreABadHitRoll(Direction targetFacing, Type expected) {
    assertEquals(expected, attackFromTheLeft(targetFacing, UNLUCKY));
  }

  @ParameterizedTest
  @CsvSource({"RIGHT,HIT", "UP,HIT", "LEFT,EVADED"})
  void onlyFrontalAttacksCanBeEvaded(Direction targetFacing, Type expected) {
    assertEquals(expected, attackFromTheLeft(targetFacing, LUCKY));
  }

  @Test
  void damageIsAttackMinusDefence() {
    Combatant hero = fighter(unit("hero").build(), Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe = fighter(unit("foe").armor(3).build(), Team.ENEMIES, 2, 1, Direction.RIGHT);

    battle(UNLUCKY, hero, foe).attack(hero, foe);

    // Attack 5*3 + 10 against defence 5 + 5/2 + 3.
    assertEquals(65 - 15, foe.getHealth());
  }

  @ParameterizedTest
  @CsvSource({"RIGHT,100", "UP,80", "LEFT,70"})
  void hitChanceDependsOnTheAngle(Direction targetFacing, int expected) {
    Combatant hero = fighter(unit("hero").build(), Team.HEROES, 1, 1, Direction.UP);
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 2, 1, targetFacing);

    assertEquals(expected, battle(UNLUCKY, hero, foe).hitChance(hero, foe));
  }

  @ParameterizedTest
  @CsvSource({"80,70", "100,90", "105,95", "120,100"})
  void accuracyAboveAHundredMakesUpForEvasion(int accuracy, int expected) {
    Combatant hero =
        fighter(unit("hero").accuracy(accuracy).build(), Team.HEROES, 1, 1, Direction.UP);
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 2, 1, Direction.LEFT);

    assertEquals(expected, battle(UNLUCKY, hero, foe).hitChance(hero, foe));
  }

  @Test
  void aCriticalHitRaisesTheAttackBeforeTheDefence() {
    Combatant hero =
        fighter(
            unit("hero").critChance(100).critBonus(50).build(),
            Team.HEROES,
            1,
            1,
            Direction.RIGHT);
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 2, 1, Direction.RIGHT);

    battle(UNLUCKY, hero, foe).attack(hero, foe);

    // Attack 25 becomes 37, against defence 7.
    assertEquals(65 - 30, foe.getHealth());
  }

  /** The attack is 25. Neither armor nor a shield helps those around, nor does a miss. */
  @ParameterizedTest
  @CsvSource({"RIGHT,HIT", "LEFT,MISSED"})
  void tramplingHurtsThoseAroundTheTargetWhateverHappensToIt(Direction facing, Type first) {
    Combatant giant =
        fighter(unit("giant").tramplePercent(40).build(), Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant friend = fighter(unit("friend").build(), Team.HEROES, 2, 0, Direction.RIGHT);
    Combatant target = fighter(unit("target").build(), Team.ENEMIES, 2, 1, facing);
    Combatant corner =
        fighter(unit("corner").armor(99).block(100).build(), Team.ENEMIES, 3, 2, Direction.LEFT);
    Combatant away = fighter(unit("away").build(), Team.ENEMIES, 4, 1, Direction.LEFT);

    List<BattleEvent> events =
        battle(UNLUCKY, giant, friend, target, corner, away).attack(giant, target);

    assertEquals(first, events.getFirst().type());
    assertEquals(65 - 10, corner.getHealth());
    assertEquals(65, away.getHealth());
    assertEquals(65, friend.getHealth());
    assertEquals(1, events.stream().filter(event -> event.type() == Type.TRAMPLED).count());
  }

  @Test
  void aWeaponCanAddDamageAndStatusesToEveryHit() {
    List<Ability> onHit =
        List.of(
            Ability.Damage.builder().element(Element.FIRE).amount(List.of(9)).build(),
            Ability.Inflict.builder().status("poison").chance(List.of(100)).build());
    Combatant hero =
        fighter(unit("hero").onHit(onHit).build(), Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe =
        fighter(
            unit("foe").resistances(Map.of(Element.FIRE, 4)).build(),
            Team.ENEMIES,
            2,
            1,
            Direction.RIGHT);
    Battle battle = battle(UNLUCKY, hero, foe);
    // Attack 25 against defence 7, and what the resistance leaves of the fire.
    assertEquals(18 + 5, battle.basicDamage(hero, foe));
    assertEquals(Map.of("Poison", 100), battle.statusChances(hero, foe));

    battle.attack(hero, foe);

    assertEquals(65 - 23, foe.getHealth());
    assertEquals(Set.of(POISON), foe.statuses().keySet());
  }

  @Test
  void skillForecastsIncludeResistances() {
    Combatant hero = fighter(unit("hero").build(), Team.HEROES, 1, 1, Direction.UP);
    Combatant foe =
        fighter(
            unit("foe")
                .resistances(Map.of(Element.ICE, 5))
                .statusResistances(Map.of("stun", 50))
                .build(),
            Team.ENEMIES,
            2,
            1,
            Direction.UP);
    Battle battle = battle(UNLUCKY, hero, foe);
    Skill skill =
        Skill.builder().damage(Map.of(Element.ICE, 20)).statuses(Map.of("stun", 60)).build();

    assertEquals(15, battle.skillDamage(skill, foe));
    assertEquals(Map.of("Stun", 30), battle.statusChances(skill, foe));
  }

  @Test
  void aUnitRepositionsWithinItsAreaUntilItActs() {
    Combatant hero = fighter(unit("hero").build(), Team.HEROES, 0, 0, Direction.RIGHT);
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 4, 0, Direction.RIGHT);
    Battle battle = battle(LUCKY, hero, foe);
    Set<GridPos> area = battle.reachable(hero);

    battle.move(hero, GridPos.of(0, 3));
    assertEquals(area, battle.reachable(hero));
    GridPos tooFar = GridPos.of(0, 4);
    assertThrows(IllegalArgumentException.class, () -> battle.move(hero, tooFar));

    // From one end of the area straight to the other, further than a single move would reach.
    BattleEvent walk = battle.move(hero, GridPos.of(3, 0)).getFirst();
    assertTrue(area.containsAll(walk.path()));
    assertEquals(Direction.RIGHT, hero.getFacing());

    battle.attack(hero, foe);
    assertEquals(Set.of(GridPos.of(3, 0)), battle.reachable(hero));
    assertTrue(battle.phaseComplete());
    assertThrows(IllegalStateException.class, () -> battle.attack(hero, foe));

    battle.endPhase();
    battle.endPhase();
    assertTrue(battle.reachable(hero).contains(GridPos.of(3, 3)));
    assertFalse(battle.reachable(hero).contains(GridPos.of(0, 1)));
  }

  @Test
  void opponentsBlockTheWayButAlliesDoNot() {
    Terrain corridor = pos -> pos.y() == 0 && pos.x() >= 0 && pos.x() < 10;
    Combatant hero = fighter(unit("hero").build(), Team.HEROES, 0, 0, Direction.RIGHT);
    Combatant ally = fighter(unit("ally").build(), Team.HEROES, 1, 0, Direction.RIGHT);
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 3, 0, Direction.LEFT);
    Battle battle =
        Battle.builder().terrain(corridor).units(List.of(hero, ally, foe)).dice(UNLUCKY).build();

    assertEquals(Set.of(GridPos.of(0, 0), GridPos.of(2, 0)), battle.reachable(hero));
  }

  @Test
  void drainingBlankTargetsGivesNothing() {
    assertEquals(40 - 5 + 10, resourceAfterBiting(false));
    assertEquals(40 - 5, resourceAfterBiting(true));
  }

  @Test
  void aKillRestoresEverySlayer() {
    Combatant drainer = weakened("drainer", ResourceSource.DRAINING, 1);
    Combatant slayer = weakened("slayer", ResourceSource.SLAYING, 5);
    Combatant foe =
        Combatant.builder()
            .id("foe")
            .definition(unit("foe").build())
            .team(Team.ENEMIES)
            .stats(unit("foe").build().growth().at(1, 10))
            .position(GridPos.of(2, 1))
            .facing(Direction.RIGHT)
            .health(1)
            .build();
    Battle battle = battle(UNLUCKY, drainer, slayer, foe);

    battle.attack(drainer, foe);

    assertEquals(Outcome.WON, battle.outcome());
    assertEquals(40, drainer.getResource());
    assertEquals(47, slayer.getResource());
  }

  @Test
  void damageOverTimeHurtsOncePerTurnItLasts() {
    Combatant hero = fighter(unit("hero").build(), Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 5, 5, Direction.RIGHT);
    Battle battle = battle(UNLUCKY, hero, foe);
    foe.putStatus(POISON, POISON.turns());

    for (int i = 0; i < 8; i++) {
      battle.endPhase();
    }

    assertEquals(65 - 2 * 6, foe.getHealth());
    assertTrue(foe.statuses().isEmpty());
  }

  @Test
  void aOneTurnStunCostsExactlyOnePhase() {
    Combatant hero = fighter(unit("hero").build(), Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 5, 5, Direction.RIGHT);
    Battle battle = battle(UNLUCKY, hero, foe);
    foe.putStatus(STUN, STUN.turns());

    battle.endPhase();
    assertFalse(foe.canAct());
    battle.endPhase();
    battle.endPhase();
    assertTrue(foe.canAct());
  }

  private static Type attackFromTheLeft(Direction targetFacing, Dice dice) {
    Combatant hero = fighter(unit("hero").build(), Team.HEROES, 1, 1, Direction.UP);
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 2, 1, targetFacing);
    return battle(dice, hero, foe).attack(hero, foe).getFirst().type();
  }

  private static int resourceAfterBiting(boolean blank) {
    Combatant hero = weakened("hero", ResourceSource.DRAINING, 1);
    Combatant foe =
        fighter(
            unit("foe").properties(blank ? Set.of(Property.BLANK) : Set.of()).build(),
            Team.ENEMIES,
            2,
            1,
            Direction.RIGHT);
    battle(UNLUCKY, hero, foe).cast(hero, BITE, foe.getPosition());
    return hero.getResource();
  }

  private static Combatant weakened(String id, ResourceSource source, int y) {
    var bite = KnownSkill.builder().skill("bite").level(1).build();
    var definition = unit(id).resourceSource(source).skills(List.of(bite)).build();
    return Combatant.builder()
        .id(id)
        .definition(definition)
        .team(Team.HEROES)
        .stats(definition.growth().at(1, 10))
        .position(GridPos.of(1, y))
        .facing(Direction.RIGHT)
        .resource(40)
        .build();
  }

  private static Battle battle(Dice dice, Combatant... units) {
    return Battle.builder()
        .terrain(OPEN)
        .units(List.of(units))
        .statuses(Map.of("poison", POISON, "stun", STUN))
        .dice(dice)
        .build();
  }
}
