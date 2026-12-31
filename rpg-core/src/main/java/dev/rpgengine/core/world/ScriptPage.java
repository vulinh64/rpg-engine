package dev.rpgengine.core.world;

import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.Condition;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * What a character does while a condition holds; null means always.
 *
 * @param look what the character looks like meanwhile, or null for its usual look
 */
@Builder
public record ScriptPage(Condition when, String look, List<Command> commands) {

  public ScriptPage {
    commands = commands == null ? Collections.emptyList() : List.copyOf(commands);
  }

  public boolean active(GameState state) {
    return when == null || when.test(state);
  }
}
