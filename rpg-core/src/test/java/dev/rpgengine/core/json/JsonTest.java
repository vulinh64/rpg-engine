package dev.rpgengine.core.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import lombok.Builder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class JsonTest {

  @Builder
  private record Sample(String name, int count, boolean good) {}

  private static final JsonMapper MAPPER = Json.builder().build();

  @Test
  void allowsCommentsAndLeavingThingsOut() throws IOException {
    assertEquals(
        Sample.builder().name("a").build(),
        Json.read(() -> MAPPER.readValue("// note\n{\"name\": \"a\"}", Sample.class)));
  }

  @Test
  void writesFieldsInTheirOwnOrder() {
    assertEquals(
        "{\"name\":\"a\",\"count\":2,\"good\":true}",
        MAPPER.writeValueAsString(Sample.builder().name("a").count(2).good(true).build()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "{\"name\": ", "{\"nmae\": \"a\"}", "{\"count\": \"many\"}"})
  void reportsMistakesAsReadErrors(String json) {
    assertThrows(IOException.class, () -> Json.read(() -> MAPPER.readValue(json, Sample.class)));
  }
}
