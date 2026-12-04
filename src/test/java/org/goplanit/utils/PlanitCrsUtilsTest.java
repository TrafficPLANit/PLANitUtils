package org.goplanit.utils;

import org.geotools.referencing.CRS;
import org.goplanit.utils.geo.PlanitCrsUtils;
import org.goplanit.utils.geo.PlanitJtsCrsUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlanitCrsUtilsTest {

  @Test
  public void hasFirstTwoPlanarAxesWithLengthCompatibleUnitsTest() {
    var geographic = PlanitCrsUtils.createCoordinateReferenceSystem("EPSG:4326");
    var projected = PlanitCrsUtils.createCoordinateReferenceSystem("EPSG:3857");

    assertFalse(PlanitCrsUtils.hasFirstTwoPlanarAxesWithLengthCompatibleUnits(geographic));
    assertTrue(PlanitCrsUtils.hasFirstTwoPlanarAxesWithLengthCompatibleUnits(projected));
  }

  /**
   * The system of a code is easting or longitude first, whatever axis order the registry defines for the code: WGS84,
   * latitude first in the registry; the German grid, northing first in the registry; and an MGA zone, easting first in
   * the registry too
   */
  @Test
  public void systemOfCodeIsEastingOrLongitudeFirst() {
    for (var code : new String[] {"EPSG:4326", "EPSG:31468", "EPSG:28356"}) {
      assertEquals(CRS.AxisOrder.EAST_NORTH, CRS.getAxisOrder(PlanitCrsUtils.createCoordinateReferenceSystem(code)),
          code);
    }
  }

  /** A code naming no known system gives no system */
  @Test
  public void unknownCodeGivesNoSystem() {
    assertNull(PlanitCrsUtils.createCoordinateReferenceSystem("EPSG:999999"));
  }

  /**
   * The code written for the system of EPSG:4326 is EPSG:4326, and the system made from it again is longitude first
   */
  @Test
  public void codeWrittenForSystemGivesSameSystem() {
    var written = PlanitCrsUtils.extractSrsName(PlanitCrsUtils.createCoordinateReferenceSystem("EPSG:4326"));

    assertEquals("EPSG:4326", written);
    assertEquals(CRS.AxisOrder.EAST_NORTH, CRS.getAxisOrder(PlanitCrsUtils.createCoordinateReferenceSystem(written)));
  }

  /** PLANit's default geographic system, longitude first, is written as EPSG:4326 */
  @Test
  public void codeWrittenForDefaultGeographicSystemIsEpsg4326() {
    assertEquals("EPSG:4326", PlanitCrsUtils.extractSrsName(PlanitJtsCrsUtils.DEFAULT_GEOGRAPHIC_CRS));
  }
}
