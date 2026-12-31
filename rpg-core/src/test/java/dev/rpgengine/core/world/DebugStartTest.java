package dev.rpgengine.core.world;

import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.unit;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DebugStartTest {

  private static final GameContent CONTENT = content();

  @Test
  void startsWithWhatWasChosen() {
    World world =
        DebugStart.builder()
            .place(DebugStart.places(CONTENT).getLast())
            .level(5)
            .money(1234)
            .gear(Gear.EVERYTHING)
            .items(Map.of("cap", 2, "sword", 0))
            .build()
            .begin(CONTENT, UNLUCKY);

    GameState state = world.getState();
    PartyMember hero = state.getParty().getFirst();
    assertEquals("cellar", state.getMapId());
    assertEquals(GridPos.of(1, 0), state.getPosition());
    assertEquals(5, hero.getLevel());
    assertEquals("cap", hero.equipment().get(EquipmentSlot.HEAD).id());
    assertEquals(hero.stats().maxHealth(), hero.getHealth());
    assertEquals(1234, state.getMoney());
    assertEquals(Map.of("cap", 2), state.getInventory().contents());
  }

  @Test
  void startsAtTheUsualPlaceUnlessToldOtherwise() {
    GameState state = DebugStart.builder().level(1).build().begin(CONTENT, UNLUCKY).getState();

    assertEquals("m", state.getMapId());
    assertEquals(GridPos.of(0, 0), state.getPosition());
    assertEquals(0, state.getMoney());
  }

  @Test
  void offersEachMapOnceWithTheUsualFirst() {
    assertEquals(
        List.of("m", "cellar"), DebugStart.places(CONTENT).stream().map(Place::map).toList());
  }

  /** Two maps that lead to each other, and a third nothing leads to. */
  private static GameContent content() {
    GameContent plain = Fixtures.content(List.of("...."), List.of(), List.of());
    GameMap yard =
        plain.maps().getFirst().toBuilder().exits(List.of(exit("cellar"), exit("cellar"))).build();
    return plain.toBuilder()
        .maps(
            List.of(
                yard,
                yard.toBuilder().id("cellar").exits(List.of(exit("m"))).build(),
                yard.toBuilder().id("closed").exits(List.of()).build()))
        .items(List.of(item("cap", EquipmentSlot.HEAD), item("sword", EquipmentSlot.WEAPON)))
        .start(
            GameContent.Start.builder()
                .map("m")
                .pos(GridPos.of(0, 0))
                .level(1)
                .party(List.of("hero"))
                .build())
        .heroes(List.of(unit("hero").build()))
        .build();
  }

  private static Exit exit(String map) {
    return Exit.builder().pos(GridPos.of(3, 0)).map(map).to(GridPos.of(1, 0)).build();
  }

  private static ItemDefinition item(String id, EquipmentSlot slot) {
    return ItemDefinition.builder()
        .id(id)
        .name(id)
        .kind(ItemKind.EQUIPMENT)
        .slot(slot)
        .level(2)
        .build();
  }
}
