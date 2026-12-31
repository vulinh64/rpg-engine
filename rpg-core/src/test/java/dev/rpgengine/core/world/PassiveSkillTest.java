package dev.rpgengine.core.world;

import static dev.rpgengine.core.Fixtures.LUCKY;
import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.unit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Attribute;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.Skill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.rules.StatusDefinition;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Skills that always work, and skills that take a certain level to learn. */
class PassiveSkillTest {

  private static final SkillDefinition SPARK =
      SkillDefinition.builder()
          .id("spark")
          .name("Spark")
          .target(SkillTarget.ENEMY)
          .cost(List.of(20))
          .range(List.of(9))
          .abilities(
              List.of(
                  Ability.Damage.builder().element(Element.FIRE).amount(List.of(35)).build(),
                  Ability.Inflict.builder().status("burning").chance(List.of(100)).build()))
          .build();
  private static final StatusDefinition BURNING =
      StatusDefinition.builder()
          .id("burning")
          .name("Burning")
          .turns(3)
          .healthPercentPerTurn(-10)
          .build();

  @Test
  void heroesAndMonstersProfitFromWhatTheyHaveLearned() {
    World world = world(passive(improve(Attribute.SPEED, 2), improve(Attribute.EVASION, 10)), 1);
    PartyMember hero = world.getState().getParty().getFirst();
    assertEquals(5, hero.stats().speed());

    hero.gainExperience(500, world.getContent().experience());
    world.skills().raise(hero, world.getContent().skillsById().get("passive"));

    assertEquals(7, hero.stats().speed());
    Battle battle = world.startBattle(world.enemies().getFirst());
    for (Combatant unit : List.of(battle.unit("hero"), battle.unit("g#1"))) {
      assertEquals(7, unit.getStats().speed());
      assertEquals(20, unit.getDefinition().evasion());
      assertEquals(List.of("spark"), battle.skillsOf(unit).stream().map(Skill::id).toList());
    }
    Skill passive = world.getContent().skillsById().get("passive").at(1);
    assertFalse(battle.canUse(battle.unit("hero"), passive));
  }

  @Test
  void spellsCanCostLessAndDoMore() {
    World world =
        world(
            passive(improve(Attribute.SPELL_SAVING, 10), improve(Attribute.SPELL_DAMAGE, 5)), 1);
    Battle battle = world.startBattle(world.enemies().getFirst());

    Skill spark = battle.skillsOf(battle.unit("g#1")).getFirst();

    assertEquals(18, spark.cost());
    // 35 and an intelligence of 5, and 5% more.
    assertEquals(42, spark.damage().get(Element.FIRE));
  }

  @ParameterizedTest
  @CsvSource({"1,1,2,5", "9,9,1,0"})
  void statusesCanHurtLessAndEndSooner(int relief, int turns, int turnsLeft, int loss) {
    World world =
        world(
            passive(
                Ability.Relieve.builder().status("burning").amount(List.of(relief)).build(),
                Ability.Shorten.builder().status("burning").turns(List.of(turns)).build()),
            1);
    Battle battle = world.startBattle(world.enemies().getFirst());
    Combatant foe = battle.unit("g#1");
    battle.cast(battle.unit("hero"), battle.skillsOf(battle.unit("hero")).getFirst(), foe.getPosition());
    assertEquals(Map.of(BURNING, turnsLeft), foe.statuses());
    int before = foe.getHealth();

    battle.endPhase();

    assertEquals(before - loss, foe.getHealth());
  }

  @Test
  void walkingRegeneratesUpToThreeQuarters() {
    World world = world(passive(improve(Attribute.REGEN, 5)), 1);
    PartyMember hero = world.getState().getParty().getFirst();
    hero.learn("passive");
    hero.recover(40, 0);

    walk(world, 9);
    assertEquals(40, hero.getHealth());
    walk(world, 1);
    assertEquals(45, hero.getHealth());
    walk(world, 10);
    // Three quarters of 65.
    assertEquals(48, hero.getHealth());
    hero.recover(60, 0);
    walk(world, 10);
    assertEquals(60, hero.getHealth());
  }

  @Test
  void someSkillsNeedAHigherLevel() {
    World world = world(passive(improve(Attribute.SPEED, 1)), 5);
    PartyMember hero = world.getState().getParty().getFirst();
    SkillDefinition skill = world.getContent().skillsById().get("passive");
    hero.gainExperience(30, world.getContent().experience());
    assertTrue(hero.getLevel() < 5 && hero.getSkillPoints() > 0);
    assertFalse(world.skills().canRaise(hero, skill));
    PartySkills skills = world.skills();
    assertThrows(IllegalArgumentException.class, () -> skills.raise(hero, skill));

    hero.gainExperience(5000, world.getContent().experience());

    assertTrue(world.skills().canRaise(hero, skill));
  }

  private static void walk(World world, int steps) {
    for (int i = 0; i < steps; i++) {
      Direction direction =
          world.getState().getPosition().x() == 0 ? Direction.RIGHT : Direction.LEFT;
      assertTrue(world.step(direction));
    }
  }

  private static Ability improve(Attribute attribute, int amount) {
    return Ability.Improve.builder().attribute(attribute).amount(List.of(amount)).build();
  }

  private static SkillDefinition passive(Ability... abilities) {
    return SkillDefinition.builder()
        .id("passive")
        .name("Passive")
        .target(SkillTarget.PASSIVE)
        .abilities(List.of(abilities))
        .build();
  }

  @Test
  void monstersHaveSomeSkillsOnlyFromALevelOn() {
    KnownSkill known = KnownSkill.builder().skill("spark").level(1).fromLevel(5).build();
    UnitDefinition foe = unit("foe").skills(List.of(known)).build();

    assertEquals(List.of(), foe.atLevel(4).skills());
    assertEquals(List.of(known), foe.atLevel(5).skills());
  }

  /** The monster has learned the skill, the hero can learn it from a level on. */
  private static World world(SkillDefinition passive, int fromLevel) {
    KnownSkill spark = KnownSkill.builder().skill("spark").level(1).build();
    KnownSkill known = KnownSkill.builder().skill("passive").level(1).build();
    EnemyGroup group =
        EnemyGroup.builder()
            .id("g")
            .pos(GridPos.of(5, 0))
            .level(1)
            .units(List.of("foe"))
            .build();
    GameContent plain = Fixtures.content(List.of("........"), List.of(), List.of(group));
    GameContent content =
        plain.toBuilder()
            .skills(List.of(SPARK, passive))
            .statuses(List.of(BURNING))
            .start(
                GameContent.Start.builder()
                    .map("m")
                    .pos(GridPos.of(0, 0))
                    .level(1)
                    .party(List.of("hero"))
                    .build())
            .heroes(
                List.of(
                    unit("hero")
                        .skills(
                            List.of(
                                spark,
                                known.toBuilder().level(0).fromLevel(fromLevel).build()))
                        .build()))
            .monsters(List.of(unit("foe").skills(List.of(spark, known)).build()))
            .build();
    // Only what is certain happens, or everything that can.
    Dice dice = percent -> UNLUCKY.chance(percent) && LUCKY.chance(percent);
    return World.newGame(content, dice);
  }
}
