package org.goplanit.utils;

import org.goplanit.utils.unit.DistanceUnit;
import org.goplanit.utils.unit.Unit;
import org.goplanit.utils.unit.UnitType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Distances converted between metres, kilometres, miles, feet and nautical miles, each unit also to itself
 *
 * @author markr
 */
public class DistanceUnitTest {

  /** 2 km is 2,000 m and 2,000 m is 2 km, and either unit converted to itself keeps the value */
  @Test
  public void testDistanceUnits() {
    assertEquals(2_000, DistanceUnit.convertKmTo(UnitType.METER, 2));
    assertEquals(2, DistanceUnit.convertKmTo(UnitType.KM, 2));
    assertEquals(2, DistanceUnit.convertMeterTo(UnitType.KM, 2_000));
    assertEquals(2_000, DistanceUnit.convertMeterTo(UnitType.METER, 2_000));

    assertEquals(2_000, Unit.KM.convertTo(Unit.METER, 2));
    assertEquals(2, Unit.KM.convertTo(Unit.KM, 2));
  }

  /** a mile is 1,609.344 m and a foot 0.3048 m, so miles and feet convert to and from metres, kilometres and each
   * other */
  @Test
  public void testMilesAndFeet() {
    assertEquals(1_609.344, Unit.MILE.convertTo(Unit.METER, 1), 1e-9);
    assertEquals(1.609344, Unit.MILE.convertTo(Unit.KM, 1), 1e-12);
    assertEquals(1, Unit.KM.convertTo(Unit.MILE, 1.609344), 1e-12);
    assertEquals(0.3048, Unit.FOOT.convertTo(Unit.METER, 1), 1e-12);
    assertEquals(1, DistanceUnit.convertMeterTo(UnitType.FOOT, 0.3048), 1e-12);
    assertEquals(1_000, DistanceUnit.convertKmTo(UnitType.FOOT, 0.3048), 1e-9);
    assertEquals(5_280, Unit.MILE.convertTo(Unit.FOOT, 1), 1e-9);
  }

  /** a nautical mile is 1,852 m, so it converts to and from metres, kilometres and miles */
  @Test
  public void testNauticalMiles() {
    assertEquals(1_852, Unit.NAUTICAL_MILE.convertTo(Unit.METER, 1), 1e-9);
    assertEquals(1.852, Unit.NAUTICAL_MILE.convertTo(Unit.KM, 1), 1e-12);
    assertEquals(1, DistanceUnit.convertKmTo(UnitType.NAUTICAL_MILE, 1.852), 1e-12);
    assertEquals(1_852 / 1_609.344, Unit.NAUTICAL_MILE.convertTo(Unit.MILE, 1), 1e-12);
  }
}
