package org.goplanit.utils.unit;

import org.goplanit.utils.exceptions.ExceptionUtils;

import java.util.Objects;

/**
 * A length of time in the unit it was given in, such as 30 minutes
 * <p>
 * For example, a time period of 30 minutes, taken in hours:
 * </p>
 * <pre>
 * var duration = DurationWithUnit.of(30, Unit.MINUTE);
 * double hours = duration.convertTo(Unit.HOUR); // 0.5
 * </pre>
 * <p>
 * It exists so that settings keep a duration as their user wrote it: 30 minutes stays 30 minutes when written back,
 * where a number of seconds would no longer say which unit it was given in. Whoever uses it converts it to the unit it
 * needs. Two durations are equal when their values and units are, so 30 minutes is not equal to half an hour.
 * </p>
 *
 * @author markr
 */
public final class DurationWithUnit {

  /** the value, in the unit */
  private final double value;

  /** the unit of the value */
  private final TimeUnit unit;

  /**
   * Constructor
   *
   * @param value in the unit
   * @param unit of the value
   */
  private DurationWithUnit(double value, TimeUnit unit) {
    this.value = value;
    this.unit = unit;
  }

  /**
   * Make a duration of a value in a unit
   *
   * @param value in the unit
   * @param unit of the value
   * @return the duration
   * @throws IllegalArgumentException when there is no unit
   */
  public static DurationWithUnit of(double value, TimeUnit unit) {
    ExceptionUtils.throwIllegalArgumentIf(unit == null, "A duration needs a unit");
    return new DurationWithUnit(value, unit);
  }

  /**
   * The value, in the unit
   *
   * @return the value
   */
  public double getValue() {
    return value;
  }

  /**
   * The unit of the value
   *
   * @return the unit
   */
  public TimeUnit getUnit() {
    return unit;
  }

  /**
   * The duration in another unit, such as 0.5 for 30 minutes in hours
   *
   * @param to the unit to give the duration in
   * @return the duration in that unit
   */
  public double convertTo(TimeUnit to) {
    return unit.convertTo(to, value);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean equals(Object other) {
    return other instanceof DurationWithUnit && Double.compare(value, ((DurationWithUnit) other).value) == 0
        && unit.equals(((DurationWithUnit) other).unit);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int hashCode() {
    return Objects.hash(value, unit);
  }

  /**
   * The value and the name of the unit, such as 30.0 MINUTE
   *
   * @return the text
   */
  @Override
  public String toString() {
    return value + " " + unit.getUnitType().name();
  }
}
