package dev.rpgengine.core.content;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.fasterxml.jackson.databind.type.TypeFactory;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Writes game data as {@link ContentLoader} reads it, for people to read and compare: what is left
 * out has its usual value, and short things stay on one line.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class ContentWriter {

  /** Sets and maps have no order of their own, and would come out differently every time. */
  private static final class SortedSetSerializer extends StdSerializer<Set<?>> {

    private SortedSetSerializer() {
      super(TypeFactory.defaultInstance().constructCollectionType(Set.class, Object.class));
    }

    @Override
    public void serialize(Set<?> values, JsonGenerator json, SerializerProvider provider)
        throws IOException {
      json.writeStartArray();
      for (Object value : values.stream().sorted().toList()) {
        json.writePOJO(value);
      }
      json.writeEndArray();
    }
  }

  private static final ObjectMapper MAPPER =
      JsonMapper.builder()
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
        || value.isContainerNode() && value.isEmpty()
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
    return MAPPER.getNodeFactory().textNode(text).toString();
  }
}
