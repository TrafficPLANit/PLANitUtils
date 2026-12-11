package org.goplanit.utils.unit;

/**
 * A unit of speed: a distance unit per a time unit, such as miles per hour
 * <pre>
 * var milesPerHour = SpeedUnit.of(Unit.MILE, Unit.HOUR);
 * double kmPerHour = milesPerHour.convertTo(Unit.KM_HOUR, 50); // 50 mph is 80.4672 km/h
 * </pre>
 * <p>
 * It exists so a speed's unit can be given, and asked for, by its two parts, as a settings file gives it in
 * {@code {distance: MILE, time: HOUR}}. Otherwise it converts as any grouped unit does.
 * </p>
 *
 * @author markr
 */
public final class SpeedUnit extends GroupUnit {

  /** the distance unit, such as miles */
  private final DistanceUnit distanceUnit;

  /** the time unit, such as hours */
  private final TimeUnit timeUnit;

  /**
   * Constructor
   *
   * @param distanceUnit the distance unit
   * @param timeUnit the time unit the distance is per
   */
  private SpeedUnit(DistanceUnit distanceUnit, TimeUnit timeUnit) {
    super(new GroupUnit(distanceUnit), timeUnit);
    this.distanceUnit = distanceUnit;
    this.timeUnit = timeUnit;
  }

  /**
   * The speed unit of a distance unit per a time unit, such as {@code of(Unit.FOOT, Unit.MINUTE)} for feet per minute
   *
   * @param distanceUnit the distance unit
   * @param timeUnit the time unit the distance is per
   * @return the speed unit
   */
  public static SpeedUnit of(DistanceUnit distanceUnit, TimeUnit timeUnit) {
    return new SpeedUnit(distanceUnit, timeUnit);
  }

  /**
   * The distance unit, such as miles for miles per hour
   *
   * @return the distance unit
   */
  public DistanceUnit getDistanceUnit() {
    return distanceUnit;
  }

  /**
   * The time unit the distance is per, such as hours for miles per hour
   *
   * @return the time unit
   */
  public TimeUnit getTimeUnit() {
    return timeUnit;
  }
}
