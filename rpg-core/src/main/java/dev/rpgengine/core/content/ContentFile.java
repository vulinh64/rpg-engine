package dev.rpgengine.core.content;

import java.util.List;
import java.util.function.Function;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The parts of a game's data that have a file of their own. Everything else is in the main file. */
@Getter
@RequiredArgsConstructor
public enum ContentFile {
  STATUSES("statuses.json", "statuses", GameContent::statuses),
  SPELLS("spells.json", "skills", GameContent::skills),
  ITEMS("items.json", "items", GameContent::items),
  HEROES("heroes.json", "heroes", GameContent::heroes),
  MONSTERS("monsters.json", "monsters", GameContent::monsters),
  QUESTS("quests.json", "quests", GameContent::quests),
  SHOPS("shops.json", "shops", GameContent::shops);

  public static final String MAIN = "game.json";

  private final String fileName;

  /** The component of {@link GameContent} it holds. */
  private final String field;

  private final Function<GameContent, List<?>> entries;
}
