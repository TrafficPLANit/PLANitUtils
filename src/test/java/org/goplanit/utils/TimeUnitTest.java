package org.goplanit.utils;

import org.goplanit.utils.misc.ComparablePair;
import org.goplanit.utils.misc.Pair;
import org.goplanit.utils.unit.DurationWithUnit;
import org.goplanit.utils.unit.TimeUnit;
import org.goplanit.utils.unit.Unit;
import org.goplanit.utils.unit.UnitType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TimeUnitTest {

  @Test
  public void timeUnitTest(){

    assertEquals(1, TimeUnit.convertMilliSecondTo(UnitType.HOUR, 3_600_000));
    assertEquals(1, TimeUnit.convertSecondTo(UnitType.HOUR, 3_600));
    assertEquals(1, TimeUnit.convertMinuteTo(UnitType.HOUR, 60));
    assertEquals(1, TimeUnit.convertHourTo(UnitType.HOUR, 1));

    var timeUnit = Unit.of(UnitType.HOUR);
    double tu_ms = timeUnit.convertTo(Unit.MILLISECOND,2);
    assertEquals(7_200_000, tu_ms);
  }

  /** A time unit is made from the name of its unit type; a name of no unit type, or of no time unit, is refused */
  @Test
  public void timeUnitByTheNameOfItsType() {
    assertEquals(Unit.MINUTE, TimeUnit.fromUnitTypeName("MINUTE"));
    assertEquals(Unit.HOUR, TimeUnit.fromUnitTypeName("HOUR"));
    assertThrows(IllegalArgumentException.class, () -> TimeUnit.fromUnitTypeName("KM"));
    assertThrows(IllegalArgumentException.class, () -> TimeUnit.fromUnitTypeName("DAY"));
  }

  /** A duration keeps the value and unit it was made of, and converts to other units */
  @Test
  public void durationWithUnitKeepsItsUnitAndConverts() {
    var duration = DurationWithUnit.of(30, Unit.MINUTE);
    assertEquals(30, duration.getValue());
    assertEquals(Unit.MINUTE, duration.getUnit());
    assertEquals(0.5, duration.convertTo(Unit.HOUR));
    assertEquals(1800, duration.convertTo(Unit.SECOND));
  }

  /**
   * Durations are equal, with equal hash codes, when their values and units are, the unit made by name as a settings file
   * gives it or taken from {@link Unit}; 30 minutes is not half an hour, being written otherwise
   */
  @Test
  public void durationsWithUnitEqualByValueAndUnit() {
    var fromName = DurationWithUnit.of(30, TimeUnit.fromUnitTypeName("MINUTE"));
    assertEquals(DurationWithUnit.of(30, Unit.MINUTE), fromName);
    assertEquals(DurationWithUnit.of(30, Unit.MINUTE).hashCode(), fromName.hashCode());
    assertNotEquals(DurationWithUnit.of(30, Unit.MINUTE), DurationWithUnit.of(0.5, Unit.HOUR));
  }

  /** Equal units have equal hash codes, simple units and units grouped from them, however they are made */
  @Test
  public void equalUnitsHaveEqualHashCodes() {
    assertEquals(Unit.MINUTE, TimeUnit.fromUnitTypeName("MINUTE"));
    assertEquals(Unit.MINUTE.hashCode(), TimeUnit.fromUnitTypeName("MINUTE").hashCode());
    var kmPerHour = Unit.of(new UnitType[] {UnitType.KM}, new UnitType[] {UnitType.HOUR});
    assertEquals(Unit.KM_HOUR, kmPerHour);
    assertEquals(Unit.KM_HOUR.hashCode(), kmPerHour.hashCode());
  }

}
