package dev.rpgengine.editor;

import atlantafx.base.theme.Styles;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;

/** The controls of a form. Every change counts at once, so there is nothing to confirm. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class Fields {

  @RequiredArgsConstructor
  private static final class LabelConverter<C> extends StringConverter<C> {
    private final Function<C, String> label;

    @Override
    public String toString(C choice) {
      return choice == null ? "" : label.apply(choice);
    }

    @Override
    public C fromString(String text) {
      throw new UnsupportedOperationException("Choices can't be typed");
    }
  }

  private static final int NUMBER_WIDTH = 72;
  private static final String NUMBER = "-?\\d{0,6}";

  static TextField text(String id, String value, Consumer<String> changed) {
    TextField field = new TextField(value);
    field.setId(id);
    field.textProperty().addListener((_, _, text) -> changed.accept(text));
    return field;
  }

  /** Half-typed numbers, such as nothing at all, are marked and don't count. */
  static TextField number(String id, int value, IntConsumer changed) {
    TextField field = new TextField(String.valueOf(value));
    field.setId(id);
    field.setPrefWidth(NUMBER_WIDTH);
    field.setMinWidth(NUMBER_WIDTH);
    field.setTextFormatter(
        new TextFormatter<>(
            change -> change.getControlNewText().matches(NUMBER) ? change : null));
    field
        .textProperty()
        .addListener(
            (_, _, text) -> {
              OptionalInt number = parse(text);
              field.pseudoClassStateChanged(Styles.STATE_DANGER, number.isEmpty());
              number.ifPresent(changed);
            });
    return field;
  }

  static <C> ComboBox<C> choice(
      String id, List<C> choices, C value, Function<C, String> label, Consumer<C> changed) {
    ComboBox<C> box = new ComboBox<>();
    box.setId(id);
    box.getItems().setAll(choices);
    box.setValue(value);
    box.setConverter(new LabelConverter<>(label));
    box.valueProperty()
        .addListener(
            (_, _, chosen) -> {
              if (chosen != null) {
                changed.accept(chosen);
              }
            });
    return box;
  }

  static VBox labelled(String text, Node control) {
    return new VBox(4, muted(text), control);
  }

  static Label muted(String text) {
    Label label = new Label(text);
    label.getStyleClass().addAll(Styles.TEXT_SMALL, Styles.TEXT_MUTED);
    return label;
  }

  static CheckBox check(String id, String text, boolean checked, Consumer<Boolean> changed) {
    CheckBox box = new CheckBox(text);
    box.setId(id);
    box.setSelected(checked);
    box.selectedProperty().addListener((_, _, now) -> changed.accept(now));
    return box;
  }

  static Label heading(String text) {
    Label label = new Label(text);
    label.getStyleClass().add(Styles.TITLE_4);
    return label;
  }

  private static OptionalInt parse(String text) {
    return text.isEmpty() || text.equals("-")
        ? OptionalInt.empty()
        : OptionalInt.of(Integer.parseInt(text));
  }
}
