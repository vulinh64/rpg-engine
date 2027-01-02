package dev.rpgengine.core.content;

import dev.rpgengine.core.json.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Loads a game with the mods from a folder. Each has a folder of its own in there, and {@link
 * ModList} says which ones to use. A mod with mistakes is left out as a whole and never stops the
 * game from loading.
 */
@RequiredArgsConstructor
public final class Mods {

  /**
   * @param active ids of the mods in use, in the order they were loaded
   * @param rejected what should have been loaded but wasn't
   * @param unusable folders that aren't mods, whether or not anything refers to them
   */
  @Builder
  public record Result(
      GameContent content, List<String> active, List<Rejected> rejected, List<Rejected> unusable) {
    public Result {
      active = active == null ? Collections.emptyList() : List.copyOf(active);
      rejected = rejected == null ? Collections.emptyList() : List.copyOf(rejected);
      unusable = unusable == null ? Collections.emptyList() : List.copyOf(unusable);
    }
  }

  /**
   * @param name a mod's id, or the name of a file or folder
   * @param problems one line each
   */
  @Builder
  public record Rejected(String name, List<String> problems) {
    public Rejected {
      problems = problems == null ? Collections.emptyList() : List.copyOf(problems);
    }
  }

  /**
   * @param tree the data it was made from, which the next mod changes
   */
  @Builder
  private record Stage(ObjectNode tree, GameContent content) {}

  private final Path folder;

  /** Finds what only the client can tell, such as maps it can't draw. */
  private final Function<GameContent, List<String>> check;

  /**
   * @throws IOException if the game's own data can't be read
   * @throws ContentException if the game's own data has mistakes
   */
  public Result load(ContentLoader.Source game) throws IOException {
    ObjectNode tree = ContentLoader.join(game);
    Stage stage = Stage.builder().tree(tree).content(ContentLoader.convert(tree)).build();
    List<String> mistakes = mistakes(stage.content());
    if (!mistakes.isEmpty()) {
      throw new ContentException(mistakes);
    }
    List<Rejected> rejected = new ArrayList<>();
    List<Rejected> unusable = new ArrayList<>();
    ModList list = ModList.read(folder);
    if (!list.problems().isEmpty()) {
      rejected.add(reject(ModList.FILE_NAME, list.problems()));
    }
    Map<String, List<Path>> folders = folders(unusable);
    List<String> active = new ArrayList<>();
    for (String id : list.ids()) {
      List<String> problems = new ArrayList<>();
      Stage next = apply(stage, folders.getOrDefault(id, List.of()), problems);
      if (problems.isEmpty()) {
        stage = next;
        active.add(id);
      } else {
        rejected.add(reject(id, problems));
      }
    }
    return Result.builder()
        .content(stage.content())
        .active(active)
        .rejected(rejected)
        .unusable(unusable)
        .build();
  }

  /** The folders of the mods by id. There may be several for one id, which is a mistake. */
  private Map<String, List<Path>> folders(List<Rejected> unusable) {
    Map<String, List<Path>> folders = new TreeMap<>();
    try (Stream<Path> files = Files.list(folder)) {
      for (Path file : files.filter(Mods::isModFolder).sorted().toList()) {
        try {
          folders.computeIfAbsent(ModInfo.read(file).id(), _ -> new ArrayList<>()).add(file);
        } catch (IOException e) {
          unusable.add(reject(name(file), List.of(e.getMessage())));
        }
      }
    } catch (IOException e) {
      unusable.add(reject(name(folder), List.of(Json.explain(e))));
    }
    return folders;
  }

  /** What the game becomes with the mod, or null if that can't be told because of problems. */
  private Stage apply(Stage stage, List<Path> places, List<String> problems) {
    if (places.isEmpty()) {
      problems.add("no folder has a " + ModInfo.FILE_NAME + " with this id");
      return null;
    }
    if (places.size() > 1) {
      problems.add(
          "several folders have this id: "
              + places.stream().map(Mods::name).collect(Collectors.joining(", ")));
      return null;
    }
    try {
      ObjectNode mod = new ModFiles(places.getFirst(), problems::add).read();
      ObjectNode tree = new ModMerge(problems::add).merge(stage.tree(), mod);
      if (!problems.isEmpty()) {
        return null;
      }
      GameContent content = convert(tree);
      problems.addAll(mistakes(content));
      return Stage.builder().tree(tree).content(content).build();
    } catch (IOException e) {
      problems.add(e.getMessage());
    } catch (RuntimeException e) {
      // The checks expect data to be halfway sensible. A mod must not stop the game even if it isn't.
      problems.add("the data is incomplete: " + e);
    }
    return null;
  }

  private List<String> mistakes(GameContent content) {
    List<String> mistakes = new ArrayList<>(ContentLoader.problems(content));
    mistakes.addAll(check.apply(content));
    return mistakes;
  }

  private static GameContent convert(ObjectNode tree) throws IOException {
    try {
      return ContentLoader.convert(tree);
    } catch (IOException e) {
      throw new IOException(place(tree, e) + Json.explain(e), e);
    }
  }

  /** Where in the data reading failed, with ids instead of positions. */
  private static String place(JsonNode tree, IOException problem) {
    if (!(problem.getCause() instanceof JacksonException json)) {
      return "";
    }
    StringBuilder place = new StringBuilder();
    JsonNode here = tree;
    for (JacksonException.Reference step : json.getPath()) {
      String name = step.getPropertyName();
      here = name == null ? here.path(step.getIndex()) : here.path(name);
      if (name == null) {
        name = ModMerge.hasId(here) ? here.get(ModMerge.ID).stringValue() : "" + (step.getIndex() + 1);
      }
      place.append(name).append(' ');
    }
    return place.isEmpty() ? "" : place.toString().strip() + ": ";
  }

  private static boolean isModFolder(Path file) {
    return Files.isDirectory(file) && !name(file).startsWith(".");
  }

  private static String name(Path file) {
    return file.getFileName().toString();
  }

  private static Rejected reject(String name, List<String> problems) {
    return Rejected.builder().name(name).problems(problems).build();
  }
}
