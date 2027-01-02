package dev.rpgengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.rpgengine.core.ability.Ability;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class AbilityKindTest {

  @Test
  void everyAbilityHasAKind() {
    Set<Class<?>> known =
        Stream.of(AbilityKind.values())
            .map(kind -> kind.getBlank().getClass())
            .collect(Collectors.toSet());

    assertEquals(Set.of(Ability.class.getPermittedSubclasses()), known);
    assertEquals(AbilityKind.values().length, known.size());
  }
}
