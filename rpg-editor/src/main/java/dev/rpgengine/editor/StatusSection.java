package dev.rpgengine.editor;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.StatusDefinition;
import java.util.List;

final class StatusSection implements Section<StatusDefinition> {

  @Override
  public String noun() {
    return "status";
  }

  @Override
  public List<StatusDefinition> entries(GameContent content) {
    return content.statuses();
  }

  @Override
  public GameContent with(GameContent content, List<StatusDefinition> entries) {
    return content.toBuilder().statuses(entries).build();
  }

  @Override
  public String id(StatusDefinition status) {
    return status.id();
  }

  @Override
  public String name(StatusDefinition status) {
    return status.name();
  }

  @Override
  public String summary(StatusDefinition status) {
    return (status.buff() ? "Buff, " : "Ailment, ")
        + (status.turns() == 1 ? "1 turn" : status.turns() + " turns");
  }

  @Override
  public StatusDefinition create(String id, String name) {
    return StatusDefinition.builder().id(id).name(name).turns(3).build();
  }

  @Override
  public StatusDefinition copy(StatusDefinition status, String id, String name) {
    return status.toBuilder().id(id).name(name).build();
  }
}
