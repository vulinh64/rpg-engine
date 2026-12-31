package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.Dice;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * A game that starts with whatever is to be tried out.
 *
 * @param place where the party starts; the usual place if left out
 * @param items item id to how many of them are in the bag
 */
@Builder
public record DebugStart(
    Place place, int level, int money, Training training, Gear gear, Map<String, Integer> items) {

  public DebugStart {
    training = training == null ? Training.BEGINNER : training;
    gear = gear == null ? Gear.STARTING : gear;
    items = items == null ? Collections.emptyMap() : Map.copyOf(items);
  }

  /** Where a party can start: the usual place first, then the way into every other map. */
  public static List<Place> places(GameContent content) {
    Map<String, Place> places = new LinkedHashMap<>();
    places.put(content.start().map(), usual(content));
    content.maps().stream()
        .flatMap(map -> map.exits().stream())
        .forEach(
            exit ->
                places.putIfAbsent(
                    exit.map(), Place.builder().map(exit.map()).pos(exit.to()).build()));
    return List.copyOf(places.values());
  }

  public World begin(GameContent content, Dice dice) {
    Place from = place == null ? usual(content) : place;
    GameState state =
        new GameState(Arena.party(content, level, training, gear), from.map(), from.pos());
    state.addMoney(money);
    items.entrySet().stream()
        .filter(entry -> entry.getValue() > 0)
        .forEach(entry -> state.getInventory().add(entry.getKey(), entry.getValue()));
    return new World(content, state, dice);
  }

  private static Place usual(GameContent content) {
    return Place.builder().map(content.start().map()).pos(content.start().pos()).build();
  }
}
