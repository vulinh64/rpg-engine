package dev.rpgengine.editor;

import dev.rpgengine.core.content.GameContent;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** One kind of thing to edit, such as spells. */
interface Section<T> {

  /** What one of them is called. */
  String noun();

  List<T> entries(GameContent content);

  GameContent with(GameContent content, List<T> entries);

  String id(T entry);

  String name(T entry);

  /** A few words for the list. */
  String summary(T entry);

  /** A new one without mistakes in it. */
  T create(String id, String name);

  T copy(T entry, String id, String name);

  /** Ids that a new entry can't have. */
  default Set<String> usedIds(GameContent content) {
    return entries(content).stream().map(this::id).collect(Collectors.toSet());
  }

  /** An unused id made from the name. It stays when the name changes, because others refer to it. */
  default String newId(GameContent content, String name) {
    String base =
        name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    String start = base.isEmpty() ? noun() : base;
    Set<String> used = usedIds(content);
    return IntStream.iterate(1, i -> i + 1)
        .mapToObj(i -> i == 1 ? start : start + "-" + i)
        .filter(id -> !used.contains(id))
        .findFirst()
        .orElseThrow();
  }
}
