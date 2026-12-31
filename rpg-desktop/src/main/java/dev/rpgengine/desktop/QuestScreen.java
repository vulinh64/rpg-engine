package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.quest.QuestDefinition;
import dev.rpgengine.core.quest.QuestStatus;
import dev.rpgengine.core.quest.QuestStep;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.QuestLog;
import java.util.List;
import java.util.stream.Stream;

/** The party's quests: open ones first, then finished ones, with the details of the chosen one. */
final class QuestScreen extends ScreenAdapter {

  private static final int LEFT = 36;
  private static final int DETAILS = 246;
  private static final int WIDTH = 364;
  private static final int FIRST_ROW = 72;
  private static final int ROW = 22;
  private static final int VISIBLE = 15;

  private final RpgGame game;
  private final Canvas canvas;
  private final QuestLog log;
  private final QuestText text;
  private final List<QuestLog.Stage> quests;
  private int chosen;

  QuestScreen(RpgGame game) {
    this.game = game;
    this.canvas = game.getCanvas();
    this.log = game.getWorld().getState().getQuests();
    this.text = new QuestText(game.getWorld().getContent());
    this.quests = Stream.concat(log.open().stream(), log.finished().stream()).toList();
  }

  @Override
  public void render(float delta) {
    if (Keys.quests() || Keys.cancel()) {
      game.explore();
      return;
    }
    if (!quests.isEmpty()) {
      chosen = Keys.select(chosen, quests.size());
    }
    draw();
  }

  private void draw() {
    canvas.begin();
    canvas.panel(20, 20, 212, Canvas.HEIGHT - 40f);
    canvas.panel(232, 20, Canvas.WIDTH - 252f, Canvas.HEIGHT - 40f);
    canvas.text("Quests", LEFT, 36, Color.GOLD);
    int first = Math.max(0, chosen - VISIBLE + 1);
    for (int i = first; i < Math.min(quests.size(), first + VISIBLE); i++) {
      canvas.text(
          quests.get(i).quest().title(),
          LEFT,
          FIRST_ROW + (i - first) * (float) ROW,
          i == chosen ? Color.GOLD : color(quests.get(i)));
    }
    if (quests.isEmpty()) {
      canvas.text("None yet", LEFT, FIRST_ROW, Color.GRAY);
      canvas.wrapped(
          "People with a gold name have something for you to do.",
          DETAILS,
          FIRST_ROW,
          WIDTH,
          Color.LIGHT_GRAY);
    } else {
      drawDetails(quests.get(chosen));
    }
    canvas.text("J or Escape closes this", LEFT, Canvas.HEIGHT - 42f, Color.GRAY);
    canvas.end();
  }

  private void drawDetails(QuestLog.Stage stage) {
    QuestDefinition quest = stage.quest();
    canvas.text(quest.title(), DETAILS, 36, Color.GOLD);
    canvas.text(
        QuestText.kind(quest) + ", from the " + giver(quest), DETAILS, 56, Color.LIGHT_GRAY);
    boolean done = stage.status() == QuestStatus.DONE;
    float y = 90;
    // What comes later stays a surprise.
    for (int i = 0; i <= stage.step(); i++) {
      boolean past = done || i < stage.step();
      QuestStep step = quest.steps().get(i);
      String count =
          step.item() == null || past
              ? ""
              : " (%d of %d)".formatted(log.collected(step), step.count());
      canvas.text(past ? "x" : ">", DETAILS, y, past ? Color.GRAY : Color.WHITE);
      y +=
          canvas.wrapped(
                  step.text() + count, DETAILS + 16f, y, WIDTH - 16f, past ? Color.GRAY : Color.WHITE)
              + 10;
    }
    y += 10;
    canvas.text(done ? "It brought" : "Reward", DETAILS, y, Color.SKY);
    for (String line : text.reward(quest.reward())) {
      y += 20;
      canvas.text(line, DETAILS + 16f, y, Color.LIGHT_GRAY);
    }
  }

  private String giver(QuestDefinition quest) {
    return game.getWorld().getContent().maps().stream()
        .flatMap(map -> map.npcs().stream())
        .filter(npc -> npc.id().equals(quest.giver()))
        .map(Npc::name)
        .findFirst()
        .orElse(quest.giver());
  }

  private static Color color(QuestLog.Stage stage) {
    return switch (stage.status()) {
      case READY -> Color.LIME;
      case DONE -> Color.GRAY;
      case NEW, ACTIVE -> Color.WHITE;
    };
  }
}
