package dev.rpgengine.core.content;

import dev.rpgengine.core.json.Json;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.ser.std.StdSerializer;
import tools.jackson.databind.type.TypeFactory;

/**
 * Writes game data as {@link ContentLoader} reads it, for people to read and compare: what is left
 * out has its usual value, and short things stay on one line.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class ContentWriter {

  /** Sets and maps have no order of their own, and would come out differently every time. */
  private static final class SortedSetSerializer extends StdSerializer<Set<?>> {

    private SortedSetSerializer() {
      super(
          TypeFactory.createDefaultInstance().constructCollectionType(Set.class, Object.class));
    }

    @Override
    public void serialize(Set<?> values, JsonGenerator json, SerializationContext context) {
      json.writeStartArray();
      for (Object value : values.stream().sorted().toList()) {
        json.writePOJO(value);
      }
      json.writeEndArray();
    }
  }

  private static final JsonMapper MAPPER =
      Json.builder()
          .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
          .addModule(new SimpleModule().addSerializer(new SortedSetSerializer()))
          .build();
  private static final int WIDTH = 110;

  static String write(List<?> entries) {
    List<String> parts = new ArrayList<>();
    for (Object entry : entries) {
      parts.add("  " + format(tidy(MAPPER.valueToTree(entry)), "  "));
    }
    return parts.isEmpty() ? "[]\n" : "[\n" + String.join(",\n", parts) + "\n]\n";
  }

  /** Leaves out empty fields and writes a list of one number as that number. */
  private static JsonNode tidy(JsonNode node) {
    if (node instanceof ArrayNode array) {
      ArrayNode tidied = MAPPER.createArrayNode();
      array.forEach(element -> tidied.add(tidy(element)));
      return tidied.size() == 1 && tidied.get(0).isNumber() ? tidied.get(0) : tidied;
    }
    if (node instanceof ObjectNode object) {
      ObjectNode tidied = MAPPER.createObjectNode();
      object
          .properties()
          .forEach(
              field -> {
                if (!isUsual(field.getValue())) {
                  tidied.set(field.getKey(), tidy(field.getValue()));
                }
              });
      return tidied;
    }
    return node;
  }

  private static boolean isUsual(JsonNode value) {
    return value.isNull()
        || value.isContainer() && value.isEmpty()
        || value.isBoolean() && !value.booleanValue()
        || value.isNumber() && value.intValue() == 0;
  }

  private static String format(JsonNode node, String indent) {
    String line = onOneLine(node);
    if (node.isValueNode() || indent.length() + line.length() <= WIDTH) {
      return line;
    }
    String inner = indent + "  ";
    List<String> parts = new ArrayList<>();
    if (node.isArray()) {
      for (JsonNode element : node) {
        parts.add(inner + format(element, inner));
      }
    } else {
      for (var field : node.properties()) {
        parts.add(inner + quoted(field.getKey()) + ": " + format(field.getValue(), inner));
      }
    }
    String content = "\n" + String.join(",\n", parts) + "\n" + indent;
    return node.isArray() ? "[" + content + "]" : "{" + content + "}";
  }

  private static String onOneLine(JsonNode node) {
    if (node.isArray()) {
      return StreamSupport.stream(node.spliterator(), false)
          .map(ContentWriter::onOneLine)
          .collect(Collectors.joining(", ", "[", "]"));
    }
    if (node.isObject()) {
      return node.properties().stream()
          .map(field -> quoted(field.getKey()) + ": " + onOneLine(field.getValue()))
          .collect(Collectors.joining(", ", "{", "}"));
    }
    return node.toString();
  }

  private static String quoted(String text) {
    return MAPPER.getNodeFactory().stringNode(text).toString();
  }
}
