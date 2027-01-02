package dev.rpgengine.core.world;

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
import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.Skill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillPoints;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.save.SaveException;
import dev.rpgengine.core.save.SaveGame;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.ScriptRunner;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PartySkillsTest {

  private static final SkillDefinition FIREBALL =
      SkillDefinition.builder()
          .id("fireball")
          .name("Fireball")
          .target(SkillTarget.ENEMY)
          .levels(3)
          .points(List.of(1, 1, 2))
          .cost(List.of(4, 6, 9))
          .range(List.of(4))
          .abilities(
              List.of(
                  Ability.Damage.builder()
                      .element(Element.FIRE)
                      .amount(List.of(10, 20, 35))
                      .build()))
          .build();
  private static final SkillDefinition NOVA =
      FIREBALL.toBuilder().id("nova").name("Nova").build();
  private static final SkillDefinition ULTIMA =
      FIREBALL.toBuilder().id("ultima").name("Ultima").levels(1).build();
  private static final GameContent CONTENT =
      Fixtures.content(
              List.of("........"),
              List.of(),
              List.of(
                  EnemyGroup.builder()
                      .id("g")
                      .pos(GridPos.of(5, 0))
                      .level(1)
                      .units(List.of("foe"))
                      .build()))
          .toBuilder()
          .levelCap(30)
          .skills(List.of(FIREBALL, NOVA, ULTIMA))
          .heroes(
              List.of(
                  unit("drainer").skills(List.of(known("fireball", 1), known("nova", 0))).build(),
                  unit("slayer").build(),
                  unit("foe").build()))
          .build();

  @ParameterizedTest
  @CsvSource({"1,0", "2,1", "9,8", "10,18", "11,19", "20,37", "30,56"})
  void strongLevelsBringTenPointsInsteadOfOne(int level, int points) {
    assertEquals(points, SkillPoints.DEFAULT.upTo(level));
  }

  @Test
  void levellingUpBringsThePointsOfEveryLevelPassed() {
    PartyMember hero = hero(World.newGame(CONTENT, UNLUCKY));

    int gained = hero.gainExperience(10 * 55 - 55, CONTENT.experience());

    assertEquals(SkillPoints.DEFAULT.upTo(1 + gained), hero.getSkillPoints());
  }

  @Test
  void aSkillIsRaisedUntilThePointsOrTheLevelsRunOut() {
    World world = World.newGame(CONTENT, UNLUCKY);
    PartyMember hero = hero(world);
    PartySkills skills = world.skills();
    assertFalse(skills.canRaise(hero, FIREBALL));
    reachLevel(hero, 5);

    skills.raise(hero, FIREBALL);
    skills.raise(hero, FIREBALL);

    assertEquals(3, hero.skillLevel("fireball"));
    assertEquals(4 - 1 - 2, hero.getSkillPoints());
    assertFalse(skills.canRaise(hero, FIREBALL));
    assertThrows(IllegalArgumentException.class, () -> skills.raise(hero, FIREBALL));

    skills.raise(hero, NOVA);
    assertEquals(1, hero.skillLevel("nova"));
    assertFalse(skills.canRaise(hero, NOVA));
  }

  @Test
  void onlyOwnSkillsCanBeRaised() {
    World world = World.newGame(CONTENT, UNLUCKY);
    PartyMember slayer = world.getState().getParty().getLast();
    reachLevel(slayer, 5);

    assertFalse(world.skills().canRaise(slayer, FIREBALL));
  }

  @Test
  void battlesUseTheLearnedLevelAndHideWhatIsNotLearned() {
    World world = World.newGame(CONTENT, UNLUCKY);
    PartyMember hero = hero(world);
    reachLevel(hero, 2);
    world.skills().raise(hero, FIREBALL);

    Battle battle = world.startBattle(world.enemies().getFirst());
    Combatant caster = battle.living(Team.HEROES).getFirst();
    Combatant foe = battle.living(Team.ENEMIES).getFirst();
    List<Skill> usable = battle.skillsOf(caster);

    int power = hero.stats().intelligence();
    assertEquals(List.of(FIREBALL.at(2).castBy(hero.stats())), usable);
    assertEquals(20 + power, battle.skillDamage(usable.getFirst(), foe));
    assertFalse(battle.canUse(caster, FIREBALL.at(3)));
    assertFalse(battle.canUse(caster, NOVA.at(1)));
    assertTrue(battle.canUse(caster, FIREBALL.at(2)));
  }

  @Test
  void savesKeepSkillsAndPoints() throws SaveException {
    World world = World.newGame(CONTENT, UNLUCKY);
    reachLevel(hero(world), 4);
    world.skills().raise(hero(world), FIREBALL);

    PartyMember loaded = hero(World.restore(CONTENT, world.save(), UNLUCKY));

    assertEquals(2, loaded.skillLevel("fireball"));
    assertEquals(0, loaded.skillLevel("nova"));
    assertEquals(2, loaded.getSkillPoints());
  }

  @Test
  void aSkillCanScaleWithOtherAttributesThanIntelligence() {
    Stats caster = Stats.builder().strength(34).vitality(33).intelligence(13).build();
    SkillDefinition blow =
        FIREBALL.toBuilder()
            .scaling(Map.of(Attribute.STRENGTH, 100, Attribute.VITALITY, 50))
            .build();

    assertEquals(Map.of(Element.FIRE, 10 + 13), FIREBALL.at(1).castBy(caster).damage());
    assertEquals(Map.of(Element.FIRE, 10 + 34 + 16), blow.at(1).castBy(caster).damage());
  }

  @Test
  void nothingElseThanTheCoreAttributesScalesASkill() {
    SkillDefinition odd = FIREBALL.toBuilder().scaling(Map.of(Attribute.ARMOR, 100)).build();

    assertTrue(
        ContentLoader.problems(CONTENT.toBuilder().skills(List.of(odd, NOVA, ULTIMA)).build())
            .contains(
                "skill fireball: can only scale with strength, intelligence, vitality and speed,"
                    + " from 0% up"));
  }

  @Test
  void anEventTeachesWhatPointsCannotBuy() throws SaveException {
    World world = World.newGame(CONTENT, UNLUCKY);
    reachLevel(hero(world), 10);
    assertFalse(world.skills().canRaise(hero(world), ULTIMA));

    Command teach = Command.Teach.builder().skill("ultima").build();
    new ScriptRunner(List.of(teach), world.getState()).next();

    World loaded = World.restore(CONTENT, world.save(), UNLUCKY);
    for (PartyMember member : loaded.getState().getParty()) {
      assertEquals(1, member.skillLevel("ultima"));
      assertTrue(
          member.equipped().skills().contains(known("ultima", 1)), member.getDefinition().id());
    }
  }

  @Test
  void pointsSpentOnSkillsAHeroNoLongerHasComeBack() throws SaveException {
    World world = World.newGame(CONTENT, UNLUCKY);
    reachLevel(hero(world), 6);
    world.skills().raise(hero(world), FIREBALL);
    world.skills().raise(hero(world), FIREBALL);
    world.skills().raise(hero(world), NOVA);
    Command teach = Command.Teach.builder().skill("ultima").build();
    new ScriptRunner(List.of(teach), world.getState()).next();
    assertEquals(1, hero(world).getSkillPoints());

    // Fireball is gone, and the first level of nova is free now.
    PartyMember loaded =
        hero(World.restore(withSkills(known("nova", 1)), world.save(), UNLUCKY));

    assertEquals(0, loaded.skillLevel("fireball"));
    assertEquals(1, loaded.skillLevel("nova"));
    assertEquals(1, loaded.skillLevel("ultima"));
    assertEquals(SkillPoints.DEFAULT.upTo(6), loaded.getSkillPoints());
  }

  @Test
  void anOlderSaveKeepsTheUltimateSkillWithoutSayingItWasTaught() throws SaveException {
    World world = World.newGame(CONTENT, UNLUCKY);
    SaveGame save = world.save();
    SaveGame.Member old =
        SaveGame.Member.builder()
            .unit("drainer")
            .level(2)
            .health(1)
            .skills(Map.of("fireball", 2, "ultima", 1))
            .skillPoints(0)
            .build();
    GameContent content = CONTENT.toBuilder().ultimateSkill("ultima").build();

    PartyMember loaded =
        hero(World.restore(content, save.toBuilder().party(List.of(old)).build(), UNLUCKY));

    assertEquals(1, loaded.skillLevel("ultima"));
    assertEquals(2, loaded.skillLevel("fireball"));
    assertEquals(0, loaded.getSkillPoints());
  }

  private static GameContent withSkills(KnownSkill... skills) {
    return CONTENT.toBuilder()
        .heroes(
            CONTENT.heroes().stream()
                .map(
                    unit ->
                        unit.id().equals("drainer")
                            ? unit.toBuilder().skills(List.of(skills)).build()
                            : unit)
                .toList())
        .build();
  }

  private static void reachLevel(PartyMember hero, int level) {
    while (hero.getLevel() < level) {
      hero.gainExperience(1, CONTENT.experience());
    }
  }

  private static PartyMember hero(World world) {
    return world.getState().getParty().getFirst();
  }

  private static KnownSkill known(String skill, int level) {
    return KnownSkill.builder().skill(skill).level(level).build();
  }
}
