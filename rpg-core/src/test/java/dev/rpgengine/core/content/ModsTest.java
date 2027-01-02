package dev.rpgengine.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Npc;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ModsTest {

  private static final String TWO_TONES =
      "{\"rows\": [\"....\", \"....\"], \"npcs\": ["
          + "{\"id\": \"elder\", \"name\": \"Elder\", \"pos\": {\"x\": 1, \"y\": 1}, \"pages\":"
          + " [{\"commands\": [{\"do\": \"shop\", \"shop\": \"market\"}]}]},"
          + "{\"id\": \"child\", \"name\": \"Child\", \"pos\": {\"x\": 2, \"y\": 1}}]}";

  @TempDir private Path home;

  private final Map<String, String> game = new HashMap<>();
  private List<String> clientProblems = List.of();

  ModsTest() {
    for (ContentFile file : ContentFile.values()) {
      game.put(file.getFileName(), "[]");
    }
    game.put(
        "game.json",
        """
        {
          "title": "Game", "levelCap": 5, "experience": {"base": 10, "step": 5},
          "start": {"map": "town", "pos": {"x": 0, "y": 0}, "level": 1, "party": ["hero"], "items": {"herb": 2}},
          "maps": ["town"]
        }
        """);
    game.put(
        "heroes.json",
        """
        [{"id": "hero", "name": "Hero", "attackRange": 1, "growth": {
          "strength": {"start": 5, "target": 20, "curve": 100}, "intelligence": {"start": 5, "target": 20, "curve": 100},
          "vitality": {"start": 5, "target": 20, "curve": 100}, "speed": {"start": 5, "target": 20, "curve": 100},
          "health": {"start": 20, "target": 90, "curve": 100}}}]
        """);
    game.put(
        "items.json",
        """
        [
          // A comment.
          {"id": "herb", "name": "Herb", "kind": "CONSUMABLE", "price": 10, "abilities": [{"type": "HEAL", "amount": 5}]},
          {"id": "root", "name": "Root", "kind": "CONSUMABLE", "price": 20, "abilities": [{"type": "HEAL", "amount": 9}]}
        ]
        """);
    game.put("shops.json", "[{\"id\": \"market\", \"stock\": [\"herb\"]}]");
    game.put("maps/town.json", TWO_TONES);
  }

  @Test
  void createsTheFolderWithAnEmptyList() throws IOException {
    Mods.Result loaded = load();

    assertEquals("[]\n", Files.readString(mods().resolve("mods.json")));
    assertEquals(ContentLoader.load(this::open), loaded.content());
    assertEquals(List.of(), loaded.active());
    assertEquals(List.of(), loaded.rejected());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "  \n", "[]", "// nothing yet"})
  void nothingLoadsWithoutContentInTheList(String list) throws IOException {
    mod("cheap", "items.json", "[{\"id\": \"herb\", \"price\": 1}]");
    list(list);

    Mods.Result loaded = load();

    assertEquals(10, price(loaded, "herb"));
    assertEquals(List.of(), loaded.rejected());
  }

  @Test
  void changesOnlyTheNamedFieldsAndAddsNewEntries() throws IOException {
    mod(
        "m",
        "items.json",
        """
        [
          {"id": "herb", "price": 11, "abilities": [{"type": "RESTORE", "amount": 3}]},
          {"id": "leaf", "name": "Leaf", "kind": "CONSUMABLE", "abilities": [{"type": "HEAL", "amount": 1}]}
        ]
        """);
    list("[\"m\"]");

    Mods.Result loaded = load();

    assertEquals(List.of("herb", "root", "leaf"), ids(loaded));
    ItemDefinition herb = loaded.content().itemsById().get("herb");
    assertEquals("Herb", herb.name());
    assertEquals(11, herb.price());
    assertEquals(1, herb.abilities().size());
    assertEquals(0, price(loaded, "leaf"));
  }

  @Test
  void replacesAndRemoves() throws IOException {
    mod(
        "m",
        "items.json",
        """
        [
          {"id": "herb", "replace": true, "name": "Weed", "kind": "CONSUMABLE", "price": 3, "abilities": [{"type": "HEAL", "amount": 1}]},
          {"id": "root", "remove": true}
        ]
        """);
    list("[\"m\"]");

    Mods.Result loaded = load();

    assertEquals(List.of("herb"), ids(loaded));
    assertEquals(3, price(loaded, "herb"));
  }

  @Test
  void aReplacedEntryKeepsNothing() throws IOException {
    mod("m", "items.json", "[{\"id\": \"root\", \"replace\": true, \"kind\": \"CONSUMABLE\"}]");
    list("[\"m\"]");

    assertTrue(problems(load()).contains("item root: has no name"));
  }

  @Test
  void nullTakesAFieldAway() throws IOException {
    mod(
        "m",
        "game.json",
        "{\"title\": \"Other\", \"start\": {\"money\": 5, \"items\": {\"herb\": null, \"root\": 1}}}");
    list("[\"m\"]");

    GameContent content = load().content();

    assertEquals("Other", content.title());
    assertEquals(Map.of("root", 1), content.start().items());
    assertEquals(5, content.start().money());
    assertEquals(List.of("hero"), content.start().party());
  }

  @Test
  void shopsGetMoreGoodsFromSeveralMods() throws IOException {
    mod("one", "shops.json", "[{\"id\": \"market\", \"stock\": [\"root\", \"herb\"]}]");
    mod("two", "items.json", "[{\"id\": \"nut\", \"name\": \"Nut\", \"kind\": \"CONSUMABLE\", \"price\": 4, \"abilities\": [{\"type\": \"HEAL\", \"amount\": 1}]}]");
    file("two/shops.json", "[{\"id\": \"market\", \"stock\": [\"nut\"]}]");
    mod("three", "shops.json", "[{\"id\": \"market\", \"replace\": true, \"stock\": [\"nut\"]}]");

    list("[\"one\", \"two\"]");
    assertEquals(List.of("herb", "root", "nut"), load().content().shop("market").stock());
    list("[\"one\", \"two\", \"three\"]");
    assertEquals(List.of("nut"), load().content().shop("market").stock());
  }

  @Test
  void addsAMapAndAWayToIt() throws IOException {
    mod("m", "maps/new_cave.json", "{\"rows\": [\"..\"]}");
    file(
        "m/maps/town.json",
        """
        {
          "npcs": [{"id": "elder", "name": "Old Elder"}, {"id": "child", "remove": true},
            {"id": "guide", "pos": {"x": 3, "y": 1}}],
          "exits": [{"pos": {"x": 3, "y": 0}, "map": "new_cave", "to": {"x": 0, "y": 0}}]
        }
        """);
    list("[\"m\"]");

    GameContent content = load().content();

    assertEquals(List.of("town", "new_cave"), content.maps().stream().map(GameMap::id).toList());
    GameMap town = content.map("town");
    assertEquals(List.of("elder", "guide"), town.npcs().stream().map(Npc::id).toList());
    assertEquals("Old Elder", town.npcs().getFirst().name());
    assertEquals(1, town.npcs().getFirst().pages().size());
    assertEquals(2, town.rows().size());
    assertEquals("new_cave", town.exits().getFirst().map());
  }

  @Test
  void removesAMap() throws IOException {
    mod("m", "maps/house.json", "{\"rows\": [\"..\"]}");
    file("m/maps/town.json", "{\"remove\": true}");
    file("m/game.json", "{\"start\": {\"map\": \"house\"}}");
    list("[\"m\"]");

    assertEquals(List.of("house"), load().content().maps().stream().map(GameMap::id).toList());
  }

  @Test
  void theLastModInTheListWins() throws IOException {
    mod("a", "items.json", "[{\"id\": \"herb\", \"price\": 1}]");
    mod("b", "items.json", "[{\"id\": \"herb\", \"price\": 2}]");

    list("[\"b\", \"a\", \"b\"]");
    Mods.Result loaded = load();

    assertEquals(List.of("b", "a"), loaded.active());
    assertEquals(1, price(loaded, "herb"));
  }

  @Test
  void aBrokenModIsLeftOutAsAWhole() throws IOException {
    mod("first", "items.json", "[{\"id\": \"herb\", \"price\": 1}]");
    mod("broken", "items.json", "[{\"id\": \"herb\", \"price\": 7}]");
    file("broken/shops.json", "[{\"id\": \"market\", \"stock\": [\"ghost\"]}]");
    mod("last", "items.json", "[{\"id\": \"root\", \"price\": 3}]");
    list("[\"first\", \"broken\", \"last\"]");

    Mods.Result loaded = load();

    assertEquals(List.of("first", "last"), loaded.active());
    assertEquals(1, price(loaded, "herb"));
    assertEquals(3, price(loaded, "root"));
    assertEquals("broken", loaded.rejected().getFirst().name());
    assertEquals(List.of("shop market: unknown item ghost"), problems(loaded));
  }

  @Test
  void theClientHasASayToo() throws IOException {
    mod("m", "maps/cave.json", "{\"rows\": [\"?\"]}");
    list("[\"m\"]");

    Mods.Result loaded =
        new Mods(mods(), content -> content.maps().size() > 1 ? List.of("can't draw") : List.of())
            .load(this::open);

    assertEquals(List.of("can't draw"), problems(loaded));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "items.json | [{\"id\": \"herb\", \"pric\": 1}] | items herb pric: there is no field \"pric\"",
        "items.json | [{\"price\": 1}] | items.json: has to hold a list, and every entry needs an \"id\"",
        "items.json | {\"id\": \"herb\"} | items.json: has to hold a list, and every entry needs an \"id\"",
        "items.json | [{\"id\": \"herb\"}, {\"id\": \"herb\"}] | items herb: is there twice",
        "items.json | [{\"id\": \"ghost\", \"remove\": true}] | items ghost: can't be removed, there is none",
        "items.json | [{\"id\": \"herb\", \"remove\": 1}] | items herb remove: has to be true or false",
        "items.json | [{\"id\": \"herb\", \"remove\": true, \"replace\": true}] | items herb: can't be both replaced and removed",
        "item.json | [] | item.json: the game has no such file",
        "sub/items.json | [] | sub/items.json: the game has no such file",
        "maps/a b.json | {} | maps/a b.json: a map's file is called with letters, digits, - and _",
        "maps/town.json | [] | maps/town.json: has to hold an object",
        "maps/town.json | {\"npcs\": [{\"name\": \"X\"}]} | maps town npcs: every entry needs an \"id\"",
        "game.json | [] | game.json: has to hold an object",
        "game.json | {\"maps\": []} | game.json: maps are added as files in the folder maps/",
        "game.json | {\"items\": []} | game.json: \"items\" belongs in a file of its own",
        "game.json | {\"start\": null} | start is missing",
        "maps/town.json | {\"within\": \"sea\"} | map town: within has to be another map with a landmark",
        "maps/town.json | {\"landmark\": {\"pos\": {\"x\": 1, \"y\": 0}, \"kind\": \"TOWN\"}} | map town: its landmark isn't on the map of the world",
      })
  void saysWhatIsWrong(String file, String json, String problem) throws IOException {
    mod("m", file, json);
    list("[\"m\"]");

    Mods.Result loaded = load();

    assertEquals(List.of(problem), problems(loaded));
    assertEquals(ContentLoader.load(this::open), loaded.content());
  }

  @Test
  void saysInWhichLineJsonIsBroken() throws IOException {
    mod("m", "items.json", "[\n  {\"id\": \"herb\" \"price\": 1}\n]");
    list("[\"m\"]");

    assertTrue(problems(load()).getFirst().startsWith("items.json: line 2: "));
  }

  @Test
  void dataTheChecksCannotCopeWithIsAMistakeToo() throws IOException {
    mod("m", "maps/town.json", "{\"npcs\": [{\"id\": \"elder\", \"pages\": [{\"commands\": [null]}]}]}");
    list("[\"m\"]");

    Mods.Result loaded = load();

    assertEquals(List.of(), loaded.active());
    assertEquals(1, loaded.rejected().size());
  }

  @Test
  void otherFilesAreNotItsBusiness() throws IOException {
    mod("m", "readme.txt", "Hello");
    file("m/.git/config.json", "[");
    file("m/.settings.json", "[");
    file("loose.json", "[");
    list("[\"m\"]");

    assertEquals(List.of("m"), load().active());
  }

  @Test
  void theFolderCanHaveAnyName() throws IOException {
    file("My Mod 1.2/mod-info.json", "{\"id\": \"m\", \"description\": \"d\", \"author\": \"me\"}");
    file("My Mod 1.2/items.json", "[{\"id\": \"herb\", \"price\": 1}]");
    list("[\"m\"]");

    assertEquals(1, price(load(), "herb"));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "{\"description\": \"d\"} | needs an \"id\"",
        "{\"id\": \"a b\", \"description\": \"d\"} | needs an \"id\"",
        "{\"id\": \"x\"} | needs a \"description\"",
        "{\"id\": \"x\", \"description\": \" \"} | needs a \"description\"",
        "[1 | line 1",
        "`` | No content",
      })
  void aModHasToSayWhatItIs(String info, String problem) throws IOException {
    file("folder/mod-info.json", info);
    Files.createDirectories(mods().resolve("bare"));

    Mods.Result loaded = load();

    assertEquals(
        List.of("bare", "folder"), loaded.unusable().stream().map(Mods.Rejected::name).toList());
    assertEquals(List.of("has no mod-info.json"), loaded.unusable().getFirst().problems());
    String shown = loaded.unusable().getLast().problems().getFirst();
    assertTrue(shown.contains(problem), shown);
    assertEquals(List.of(), loaded.rejected());
  }

  @Test
  void twoFoldersWithTheSameIdAreBothLeftOut() throws IOException {
    mod("m", "items.json", "[{\"id\": \"herb\", \"price\": 1}]");
    file("copy/mod-info.json", "{\"id\": \"m\", \"description\": \"d\"}");
    list("[\"m\"]");

    Mods.Result loaded = load();

    assertEquals(List.of("several folders have this id: copy, m"), problems(loaded));
    assertEquals(10, price(loaded, "herb"));
  }

  @Test
  void mistakesInTheListDoNotStopTheOthers() throws IOException {
    mod("m", "items.json", "[{\"id\": \"herb\", \"price\": 1}]");
    list("[5, \"../data\", \"gone\", \"m\"]");

    Mods.Result loaded = load();

    assertEquals(List.of("m"), loaded.active());
    assertEquals(
        List.of("mods.json", "gone"),
        loaded.rejected().stream().map(Mods.Rejected::name).toList());
    assertEquals(
        List.of(
            "5 can't be the id of a mod",
            "\"../data\" can't be the id of a mod",
            "no folder has a mod-info.json with this id"),
        problems(loaded));
  }

  @ParameterizedTest
  @ValueSource(strings = {"{\"m\": true}", "\"m\"", "[\"m\"", "[\"m\",]", "[] [\"m\"]"})
  void anUnreadableListLoadsNothingAndStaysAsItIs(String list) throws IOException {
    mod("m", "items.json", "[{\"id\": \"herb\", \"price\": 1}]");
    list(list);

    Mods.Result loaded = load();

    assertEquals(10, price(loaded, "herb"));
    assertEquals("mods.json", loaded.rejected().getFirst().name());
    assertEquals(list, Files.readString(mods().resolve("mods.json")));
  }

  @ParameterizedTest
  @ValueSource(strings = {"UTF-8", "UTF-16LE", "UTF-16BE"})
  void readsWhatWindowsToolsWrite(String charset) throws IOException {
    mod("m", "items.json", "[{\"id\": \"herb\", \"price\": 1}]");
    Files.write(
        mods().resolve("mods.json"),
        "\uFEFF[\r\n  \"m\"\r\n]\r\n".getBytes(Charset.forName(charset)));

    assertEquals(List.of("m"), load().active());
  }

  @Test
  void mistakesInTheGameItselfAreNotHidden() {
    clientProblems = List.of("bad");

    assertThrows(ContentException.class, this::load);
  }

  @Test
  void aFolderThatCannotBeCreatedIsNoReasonToStop() throws IOException {
    Files.writeString(mods(), "a file where the folder should be");

    Mods.Result loaded = load();

    assertFalse(loaded.rejected().isEmpty());
    assertEquals(10, price(loaded, "herb"));
  }

  @Test
  void switchesModsOnAndOffAndMovesThem() throws IOException {
    mod("a", "items.json", "[]");
    Mods all = mods(List.of());
    list("// mine\n[\"gone\"]");

    all.switchOn("a");
    all.switchOn("a");
    all.switchOn("b");
    assertEquals(List.of("gone", "a", "b"), all.listed());
    assertEquals(
        "[\n  \"gone\",\n  \"a\",\n  \"b\"\n]\n", Files.readString(mods().resolve("mods.json")));

    all.move("b", -1);
    all.move("gone", -1);
    all.move("a", 1);
    all.move("other", 1);
    assertEquals(List.of("gone", "b", "a"), all.listed());

    all.switchOff("b");
    all.switchOff("gone");
    all.switchOff("a");
    assertEquals("[]\n", Files.readString(mods().resolve("mods.json")));
  }

  @Test
  void keepsWhatAnInstallerAddsMeanwhile() throws IOException {
    Mods all = mods(List.of());
    all.load(this::open);
    list("[\"installed\"]");

    all.switchOn("a");

    assertEquals(List.of("installed", "a"), all.listed());
  }

  @Test
  void neverOverwritesAListItCannotRead() throws IOException {
    Mods all = mods(List.of());
    list("[\"a\",]");

    assertThrows(IOException.class, () -> all.switchOn("b"));

    assertEquals("[\"a\",]", Files.readString(mods().resolve("mods.json")));
  }

  @Test
  void knowsEveryModWhetherInUseOrNot() throws IOException {
    mod("b", "items.json", "[]");
    mod("a", "items.json", "[]");
    list("[\"b\"]");

    assertEquals(
        List.of("a", "b"), load().installed().stream().map(Mods.Installed::id).toList());
  }

  private Mods.Result load() throws IOException {
    return mods(clientProblems).load(this::open);
  }

  private Mods mods(List<String> problems) {
    return new Mods(mods(), _ -> problems);
  }

  private ByteArrayInputStream open(String name) {
    return new ByteArrayInputStream(game.get(name).getBytes(StandardCharsets.UTF_8));
  }

  private Path mods() {
    return home.resolve("mods");
  }

  private void list(String json) throws IOException {
    file("mods.json", json);
  }

  private void mod(String id, String file, String json) throws IOException {
    file(id + "/mod-info.json", "{\"id\": \"%s\", \"description\": \"d\"}".formatted(id));
    file(id + "/" + file, json);
  }

  private void file(String name, String text) throws IOException {
    Path file = mods().resolve(name);
    Files.createDirectories(file.getParent());
    Files.writeString(file, text == null ? "" : text);
  }

  private static int price(Mods.Result loaded, String item) {
    return loaded.content().itemsById().get(item).price();
  }

  private static List<String> ids(Mods.Result loaded) {
    return loaded.content().items().stream().map(ItemDefinition::id).toList();
  }

  private static List<String> problems(Mods.Result loaded) {
    return loaded.rejected().stream().flatMap(mod -> mod.problems().stream()).toList();
  }
}
