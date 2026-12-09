package design.inherent.lootr_styled.client;

import design.inherent.reform.definition.FieldKey;
import design.inherent.reform.definition.RecordType;
import design.inherent.reform.presentation.NumericDisplay;
import design.inherent.reform.serialization.DecimalText;
import design.inherent.reform.value.ValueType;
import design.inherent.reform.value.ValueTypes;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** View parameters only; the complete settings candidate is captured by the shared host. */
record StyleGraphicSubject(Container container, boolean looted, boolean open, float lid) {
  enum Container {
    CHEST,
    TRAPPED_CHEST,
    BARREL
  }

  private static final FieldKey<Container> CONTAINER =
      FieldKey.of("container", ValueTypes.enumeration(Container.class));
  private static final FieldKey<Boolean> LOOTED = FieldKey.of("looted", ValueTypes.bool());
  private static final FieldKey<Boolean> OPEN = FieldKey.of("open", ValueTypes.bool());
  static final ValueType<Float> LID_TYPE =
      ValueTypes.numericDisplay(
          ValueTypes.floating(0, 1),
          new NumericDisplay(
                  "ratio",
                  List.of(new NumericDisplay.Unit("ratio", "Fraction", BigDecimal.ONE)),
                  new BigDecimal("0.01"),
                  Optional.empty(),
                  DecimalText.Limits.CONFIGURATION)
              .withSlider());
  private static final FieldKey<Float> LID = FieldKey.of("lid", LID_TYPE);
  static final RecordType<StyleGraphicSubject> TYPE =
      RecordType.<StyleGraphicSubject>builder(
              v ->
                  new StyleGraphicSubject(v.get(CONTAINER), v.get(LOOTED), v.get(OPEN), v.get(LID)))
          .field(CONTAINER, StyleGraphicSubject::container)
          .field(LOOTED, StyleGraphicSubject::looted)
          .field(OPEN, StyleGraphicSubject::open)
          .field(LID, StyleGraphicSubject::lid)
          .build();

  StyleGraphicSubject {
    Objects.requireNonNull(container);
    if (!Float.isFinite(lid) || lid < 0 || lid > 1)
      throw new IllegalArgumentException("Lid pose must be between zero and one");
  }

  /** The factored Open control follows the active container's native pose. */
  boolean opened() {
    return container == Container.BARREL ? open : lid > 0;
  }

  StyleGraphicSubject withContainer(Container value) {
    Objects.requireNonNull(value);
    if (value == container) return this;
    return new StyleGraphicSubject(value, looted, open, lid);
  }

  StyleGraphicSubject withLooted(boolean value) {
    return new StyleGraphicSubject(container, value, open, lid);
  }

  StyleGraphicSubject withLid(float value) {
    return new StyleGraphicSubject(container, looted, open, value);
  }

  StyleGraphicSubject withBarrelOpen(boolean value) {
    return new StyleGraphicSubject(container, looted, value, lid);
  }

  StyleGraphicSubject withOpened(boolean value) {
    return container == Container.BARREL
        ? new StyleGraphicSubject(container, looted, value, lid)
        : new StyleGraphicSubject(container, looted, open, value ? 1 : 0);
  }
}
