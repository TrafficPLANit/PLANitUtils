package org.goplanit.utils;

import org.goplanit.utils.settings.SpeedUnitSettingsConverter;
import org.goplanit.utils.unit.SpeedUnit;
import org.goplanit.utils.unit.Unit;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests of {@link SpeedUnit}, and of {@link SpeedUnitSettingsConverter} reading and writing one as its distance and
 * time unit
 *
 * @author markr
 */
public class SpeedUnitTest {

  /** Miles per hour, knots, feet per minute and metres per second convert to km per hour exactly, and back */
  @Test
  public void testSpeedUnitsConvertExactly() {
    assertEquals(80.4672, SpeedUnit.of(Unit.MILE, Unit.HOUR).convertTo(Unit.KM_HOUR, 50), 1e-9);
    assertEquals(55.56, SpeedUnit.of(Unit.NAUTICAL_MILE, Unit.HOUR).convertTo(Unit.KM_HOUR, 30), 1e-9);
    assertEquals(0.018288, SpeedUnit.of(Unit.FOOT, Unit.MINUTE).convertTo(Unit.KM_HOUR, 1), 1e-12);
    assertEquals(3.6, SpeedUnit.of(Unit.METER, Unit.SECOND).convertTo(Unit.KM_HOUR, 1), 1e-12);
    assertEquals(50, Unit.KM_HOUR.convertTo(SpeedUnit.of(Unit.MILE, Unit.HOUR), 80.4672), 1e-9);
  }

  /** A speed unit gives its distance and time unit, and equals another of the same two, with an equal hash code */
  @Test
  public void testSpeedUnitPartsAndEquality() {
    var milesPerHour = SpeedUnit.of(Unit.MILE, Unit.HOUR);
    assertEquals(Unit.MILE, milesPerHour.getDistanceUnit());
    assertEquals(Unit.HOUR, milesPerHour.getTimeUnit());
    assertEquals(SpeedUnit.of(Unit.MILE, Unit.HOUR), milesPerHour);
    assertEquals(SpeedUnit.of(Unit.MILE, Unit.HOUR).hashCode(), milesPerHour.hashCode());
    assertNotEquals(SpeedUnit.of(Unit.KM, Unit.HOUR), milesPerHour);
  }

  /**
   * A settings file gives a speed unit as {@code {distance: MILE, time: HOUR}}, and it is written back the same way. A
   * part missing, a part of the wrong kind, as in {@code {distance: HOUR, time: HOUR}}, or a field besides the two is
   * refused
   */
  @Test
  public void testSpeedUnitInSettingsFiles() {
    var converter = new SpeedUnitSettingsConverter();
    assertEquals(SpeedUnit.of(Unit.MILE, Unit.HOUR),
        converter.fromRawValue(Map.of("distance", "MILE", "time", "HOUR")));
    assertEquals(Map.of("distance", "FOOT", "time", "MINUTE"),
        converter.toRawValue(SpeedUnit.of(Unit.FOOT, Unit.MINUTE)));

    for (var refused : List.of(
        Map.of("distance", "MILE"),
        Map.of("distance", "HOUR", "time", "HOUR"),
        Map.of("distance", "MILE", "time", "KM"),
        Map.of("distance", "MILE", "time", "HOUR", "per", "LANE"))) {
      assertThrows(IllegalArgumentException.class, () -> converter.fromRawValue(refused), refused.toString());
    }
  }
}
