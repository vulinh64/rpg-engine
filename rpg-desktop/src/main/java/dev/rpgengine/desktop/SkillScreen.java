package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.rules.Skill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.world.PartyMember;
import dev.rpgengine.core.world.PartySkills;
import java.util.List;

/** Spending skill points: left and right pick a hero, up and down a skill. */
final class SkillScreen extends ScreenAdapter {

  private static final int LEFT = 40;
  private static final int RIGHT_EDGE = 600;
  private static final int FIRST_ROW = 84;
  private static final int ROW = 22;
  private static final int VISIBLE = 9;
  private static final int DETAILS = 290;

  private final RpgGame game;
  private final Canvas canvas;
  private final PartySkills skills;
  private final List<PartyMember> party;
  private final SkillText text;
  private int heroIndex;
  private int skillIndex;

  SkillScreen(RpgGame game) {
    this.game = game;
    this.canvas = game.getCanvas();
    this.skills = game.getWorld().skills();
    this.party = game.getWorld().getState().getParty();
    this.text = new SkillText(game.getWorld().getContent());
  }

  @Override
  public void render(float delta) {
    if (Keys.skills() || Keys.cancel()) {
      game.explore();
      return;
    }
    update();
    draw();
  }

  private void update() {
    if (Keys.sideways() != 0) {
      heroIndex = Math.floorMod(heroIndex + Keys.sideways(), party.size());
      skillIndex = 0;
    }
    List<SkillDefinition> known = skills.skills(hero());
    if (known.isEmpty()) {
      return;
    }
    skillIndex = Keys.select(skillIndex, known.size());
    if (Keys.confirm() && skills.canRaise(hero(), known.get(skillIndex))) {
      skills.raise(hero(), known.get(skillIndex));
    }
  }

  private PartyMember hero() {
    return party.get(heroIndex);
  }

  private void draw() {
    canvas.begin();
    canvas.panel(20, 20, Canvas.WIDTH - 40f, Canvas.HEIGHT - 40f);
    for (int i = 0; i < party.size(); i++) {
      PartyMember member = party.get(i);
      float x = LEFT + i * 140f;
      canvas.text(
          member.getDefinition().name() + "  L" + member.getLevel(),
          x,
          36,
          i == heroIndex ? Color.GOLD : Color.GRAY);
      if (member.getSkillPoints() > 0) {
        canvas.text(points(member.getSkillPoints()), x, 54, Color.LIME);
      }
    }
    List<SkillDefinition> known = skills.skills(hero());
    int first = Math.max(0, skillIndex - VISIBLE + 1);
    for (int i = first; i < Math.min(known.size(), first + VISIBLE); i++) {
      drawSkill(known.get(i), FIRST_ROW + (i - first) * ROW, i == skillIndex);
    }
    if (known.size() > VISIBLE) {
      canvas.right((skillIndex + 1) + " of " + known.size(), RIGHT_EDGE, 62, Color.GRAY);
    }
    if (known.isEmpty()) {
      canvas.text("Nothing to learn", LEFT, FIRST_ROW, Color.GRAY);
    } else {
      drawDetails(known.get(skillIndex));
    }
    canvas.text(
        "Left and right pick a hero, Enter spends points, Escape leaves",
        LEFT,
        Canvas.HEIGHT - 46f,
        Color.GRAY);
    canvas.end();
  }

  private void drawSkill(SkillDefinition skill, int y, boolean chosen) {
    int level = hero().skillLevel(skill.id());
    Color usual = level == 0 ? Color.GRAY : Color.WHITE;
    Color color = chosen ? Color.GOLD : usual;
    canvas.text(skill.name(), LEFT, y, color);
    canvas.text(
        level == 0 ? "not learned" : "level %d of %d".formatted(level, skill.levels()),
        260,
        y,
        color);
    canvas.right(
        next(skill, level),
        RIGHT_EDGE,
        y,
        skills.canRaise(hero(), skill) ? Color.LIME : Color.GRAY);
  }

  private String next(SkillDefinition skill, int level) {
    if (level == skill.levels()) {
      return "complete";
    }
    int needed = hero().levelToLearn(skill.id());
    return hero().getLevel() < needed
        ? "from level " + needed
        : points(skill.pointsFor(level + 1));
  }

  private void drawDetails(SkillDefinition skill) {
    int level = hero().skillLevel(skill.id());
    if (level > 0) {
      drawLevel("Now", skill, level, DETAILS);
    }
    if (level < skill.levels()) {
      drawLevel(level == 0 ? "Learn" : "Next", skill, level + 1, DETAILS + 54);
    }
  }

  /** The numbers include the hero's intelligence, as in battle. */
  private void drawLevel(String title, SkillDefinition skill, int level, int y) {
    Skill cast = skill.at(level).castBy(hero().stats());
    String effects =
        skill.target() == SkillTarget.PASSIVE
            ? text.bonus(Bonus.of(skill.abilities(), level))
            : text.effects(cast);
    canvas.text(title, LEFT, y, Color.SKY);
    canvas.text(SkillText.use(cast), LEFT + 60f, y, Color.LIGHT_GRAY);
    canvas.text(effects, LEFT + 60f, y + 20f, Color.WHITE);
  }

  private static String points(int count) {
    return count == 1 ? "1 point" : count + " points";
  }
}
