package dev.rpgengine.core.content;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * Lays a mod's data over that of the game. Objects are joined field by field and lists of things
 * with an id entry by entry; everything else is replaced. What goes in stays as it is.
 */
@RequiredArgsConstructor
final class ModMerge {

  static final String ID = "id";

  private static final String REPLACE = "replace";
  private static final String REMOVE = "remove";

  /** The list mods add to although its entries are only names. */
  private static final String STOCK = "stock";

  /** Fields that decide which others an object has, so that two of them can't be joined. */
  private static final List<String> KINDS = List.of("type", "do");

  private final Consumer<String> problems;

  ObjectNode merge(ObjectNode game, ObjectNode mod) {
    return object("", game, mod);
  }

  private ObjectNode object(String where, ObjectNode old, ObjectNode changes) {
    ObjectNode result = JsonNodeFactory.instance.objectNode();
    result.setAll(old);
    for (Map.Entry<String, JsonNode> change : changes.properties()) {
      String name = change.getKey();
      if (change.getValue().isNull()) {
        result.remove(name);
      } else {
        String place = where.isEmpty() ? name : where + " " + name;
        result.set(name, value(place, name, old.get(name), change.getValue()));
      }
    }
    return result;
  }

  private JsonNode value(String where, String name, JsonNode old, JsonNode change) {
    if (change instanceof ObjectNode changes && KINDS.stream().noneMatch(changes::has)) {
      return object(where, old instanceof ObjectNode present ? present : nothing(), changes);
    }
    if (change instanceof ArrayNode changes) {
      ArrayNode present =
          old instanceof ArrayNode list ? list : JsonNodeFactory.instance.arrayNode();
      return name.equals(STOCK) ? union(present, changes) : list(where, present, changes);
    }
    return change;
  }

  private ArrayNode list(String where, ArrayNode old, ArrayNode changes) {
    if (stream(old).noneMatch(ModMerge::hasId) && stream(changes).noneMatch(ModMerge::hasId)) {
      return changes;
    }
    if (!stream(changes).allMatch(ModMerge::hasId)) {
      problems.accept(where + ": every entry needs an \"id\"");
      return old;
    }
    Map<String, ObjectNode> entries = new LinkedHashMap<>();
    for (JsonNode entry : old) {
      if (entry instanceof ObjectNode known && hasId(known)) {
        entries.put(known.get(ID).stringValue(), known);
      }
    }
    Set<String> seen = new HashSet<>();
    for (JsonNode entry : changes) {
      String id = entry.get(ID).stringValue();
      if (seen.add(id)) {
        apply(where + " " + id, id, entries, (ObjectNode) entry);
      } else {
        problems.accept(where + " " + id + ": is there twice");
      }
    }
    return JsonNodeFactory.instance.arrayNode().addAll(entries.values());
  }

  private void apply(
      String where, String id, Map<String, ObjectNode> entries, ObjectNode change) {
    boolean replace = flag(where, change, REPLACE);
    if (flag(where, change, REMOVE)) {
      if (replace) {
        problems.accept(where + ": can't be both replaced and removed");
      } else if (entries.remove(id) == null) {
        problems.accept(where + ": can't be removed, there is none");
      }
      return;
    }
    ObjectNode fields = JsonNodeFactory.instance.objectNode();
    fields.setAll(change);
    fields.remove(List.of(REPLACE, REMOVE));
    ObjectNode old = replace ? nothing() : entries.getOrDefault(id, nothing());
    entries.put(id, object(where, old, fields));
  }

  private boolean flag(String where, ObjectNode change, String name) {
    JsonNode value = change.get(name);
    if (value != null && !value.isBoolean()) {
      problems.accept(where + " " + name + ": has to be true or false");
      return false;
    }
    return value != null && value.booleanValue();
  }

  static boolean hasId(JsonNode entry) {
    return entry instanceof ObjectNode && entry.has(ID) && entry.get(ID).isString();
  }

  private static ArrayNode union(ArrayNode old, ArrayNode changes) {
    Set<JsonNode> all = new LinkedHashSet<>();
    old.forEach(all::add);
    changes.forEach(all::add);
    return JsonNodeFactory.instance.arrayNode().addAll(all);
  }

  private static Stream<JsonNode> stream(ArrayNode list) {
    return StreamSupport.stream(list.spliterator(), false);
  }

  private static ObjectNode nothing() {
    return JsonNodeFactory.instance.objectNode();
  }
}
