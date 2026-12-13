package org.goplanit.utils.geo;

import java.util.logging.Level;
import java.util.logging.Logger;

import org.geotools.api.referencing.crs.CoordinateReferenceSystem;
import org.geotools.api.referencing.cs.CoordinateSystem;
import org.geotools.api.referencing.cs.CoordinateSystemAxis;
import org.geotools.referencing.CRS;
import org.goplanit.utils.epsg.ProjectedEpsgCodesByCountry;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import tech.units.indriya.unit.Units;

import javax.measure.Unit;

/** Utilities for coordinate Reference systems
 * <p>
 * Every coordinate reference system made here from a code is easting or longitude first, then northing or latitude,
 * whatever axis order the EPSG registry defines for the code. The registry gives WGS84, {@code EPSG:4326}, latitude
 * first, while PLANit holds every coordinate easting or longitude first, as JTS, WKT, Shapefile and GeoJSON do, and
 * writes it that way. So in {@code EPSG:4326} the coordinate {@code 150.512796 -34.900145} is longitude 150.51,
 * latitude -34.90, near Sydney, in memory, in every file PLANit reads or writes, and in every distance or transform;
 * read latitude first, longitude 150 would be out of range.
 * </p>
 *
 * @author markr
 *
 */
public class PlanitCrsUtils {
  
  /** the logger to use */
  private static final Logger LOGGER = Logger.getLogger(PlanitCrsUtils.class.getCanonicalName());

  /** Default constructor. */
  public PlanitCrsUtils() {
  }

  /**
   * Verify if unit is compatible with a length unit.
   *
   * @param unit to verify
   * @return true when compatible with a length unit, false otherwise
   */
  private static boolean isLengthCompatibleUnit(Unit<?> unit) {
    return unit != null && unit.getSystemUnit() != null && unit.getSystemUnit().isCompatible(Units.METRE);
  }
  
  /**
   * make sure we silence the Hsql logging that is used by CRS to collect crs for different countries.
   * Make sure this is called BEFORE it is loaded, otherwise it is too late
   */
  protected static void silenceHsqlLogging() {
    Logger.getLogger("org.hsqldb").setLevel(Level.SEVERE);
    System.setProperty("hsqldb.reconfig_logging", "false");
    /* also ignore intermediate warnings while searching for EPSG matches */
    Logger.getLogger("org.geotools.referencing.factory").setLevel(Level.SEVERE);    
  }

  /** shorthand for EPSG:4326 code (WGS84) */
  public static String EPSG_4326 = "EPSG:4326";

  /** shorthand for WGS 84 EPSG code */
  public static String EPSG_CODE_FOR_WGS84 = EPSG_4326;

  /**
   * PLANit provides some defaults for EPSG codes to consider for its most used countries. This list is not exhaustive
   * so it may fail.
   *
   * @param countryName to lookup
   * @param useFallbackIfAbsent when true use fallback web mercator instead
   * @return epsg code if present, null otherwise
   */
  public static String findProjectedCrsEpsgCodeByCountryName(String countryName, boolean useFallbackIfAbsent) {
    if (ProjectedEpsgCodesByCountry.hasEpsgDefined(countryName)) {
      return ProjectedEpsgCodesByCountry.getEpsg(countryName);
    } else if (useFallbackIfAbsent){
      return ProjectedEpsgCodesByCountry.WORLD_PROJECTED_WGS84;
    }
    return null;
  }

  /**
   * Create a coordinate reference system from its code, e.g. "EPSG:4326" for WGS84, using the underlying geotools hsql
   * authority factory, easting or longitude first whatever the registry's axis order. See
   * {@code https://docs.geotools.org/latest/userguide/library/referencing/crs.html} for why the planit build includes
   * the hsql dependency, so the codes given here can be turned into a viable CRS, and why this simple wrapper method is
   * worth having in this utility class
   * <p>
   * Always look up the CRS through this method: it keeps the geotools-HSQL dependency from messing up the logging of
   * PLANit, as the static initialiser of this class stops it from overwriting the logging configuration.
   * </p>
   * 
   * @param code for the CRS
   * @return the created coordinate reference system, null with a warning logged when no system has the code
   */
  public static CoordinateReferenceSystem createCoordinateReferenceSystem(String code) {
    var crs = code == null ? null : createCoordinateReferenceSystemWithoutWarning(code);
    if (code != null && crs == null) {
      LOGGER.warning(String.format("Unable to find coordinate reference system for %s", code));
    }
    return crs;
  }

  /**
   * The coordinate reference system of a code, as {@link #createCoordinateReferenceSystem(String)}, but logging no
   * warning when no system has the code, for a caller that reports an unknown code itself, such as the text conversion
   * of a settings value, which the loader reports as a value of the wrong type, so it is reported once
   *
   * @param code for the CRS, such as {@code EPSG:28356}
   * @return the created coordinate reference system, easting or longitude first, null when no system has the code
   */
  public static CoordinateReferenceSystem createCoordinateReferenceSystemWithoutWarning(String code) {
    silenceHsqlLogging();
    try {
      /* decode lookup is performed using the gt hsql database which is loaded as dependency in pom */
      return CRS.decode(code, true);
    } catch (Exception e) {
      return null;
    }
  }

  /**
   * Create the EPSG code for the WGS84 UTM zone covering the provided longitude/latitude location.
   *
   * <p>The code is in the standard WGS84 UTM EPSG ranges: `EPSG:32601`-`EPSG:32660` for the northern hemisphere and
   * `EPSG:32701`-`EPSG:32760` for the southern hemisphere.</p>
   *
   * @param longitudeInDegrees longitude in degrees
   * @param latitudeInDegrees latitude in degrees
   * @return EPSG code string for the matching WGS84 UTM zone
   */
  public static String createWgs84UtmZoneEpsgCode(double longitudeInDegrees, double latitudeInDegrees) {
    int utmZone = (int) Math.floor((longitudeInDegrees + 180.0) / 6.0) + 1;
    utmZone = Math.max(1, Math.min(60, utmZone));

    final int epsgBase = latitudeInDegrees >= 0.0 ? 32600 : 32700;
    return String.format("EPSG:%d", epsgBase + utmZone);
  }

  /**
   * Verify if the first two planar axes are length-compatible.
   *
   * <p>Intended for planar operations such as drawing, viewport handling and local geometric calculations, where the
   * first two axes must both use a length-compatible unit. It does not guarantee that the CRS is low-distortion or
   * otherwise optimal for the covered area.</p>
   *
   * @param crs to check
   * @return true when the first two planar axes are length-compatible, false otherwise
   */
  public static boolean hasFirstTwoPlanarAxesWithLengthCompatibleUnits(CoordinateReferenceSystem crs) {
    if (crs == null || crs.getCoordinateSystem() == null) {
      return false;
    }

    CoordinateSystem cs = crs.getCoordinateSystem();
    if (cs.getDimension() < 2) {
      return false;
    }

    for (int i = 0; i < 2; i++) {
      CoordinateSystemAxis axis = cs.getAxis(i);
      if (axis == null || !isLengthCompatibleUnit(axis.getUnit())) {
        return false;
      }
    }
    return true;
  }

  /**
   * Verify if CRS is linear and compatible with a length unit, e.g., km, m, etc. IF so distances can be computed
   * cheaply and do not need a geodetic calclulator
   *
   * @param crs to check
   * @return true when linear, false otherwise
   */
  public static boolean isLinearCRSWithLengthCompatibleUnit(CoordinateReferenceSystem crs) {
    CoordinateSystem cs = crs.getCoordinateSystem();
    for (int i = 0; i < cs.getDimension(); i++) {
      CoordinateSystemAxis axis = cs.getAxis(i);
      var unit = axis.getUnit();

      if (unit == null) continue;

      // isCompatible(Units.METRE) means:
      // - the unit is a length unit compatible with metres
      //   (metres, kilometres, etc.), not degrees.
      if (isLengthCompatibleUnit(unit)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Verify if CRS is linear and compatible with exact length unit, e.g., km, m, etc. If so distances can be computed
   * cheaply and do not need a geodetic calclulator.
   *
   * @param crs to check
   * @param desiredUnit to confirm exact compatibility with
   * @return true when linear, false otherwise
   */
  public static boolean isLinearCRSWithExactUnit(CoordinateReferenceSystem crs, Unit<?> desiredUnit) {
    CoordinateSystem cs = crs.getCoordinateSystem();
    for (int i = 0; i < cs.getDimension(); i++) {
      CoordinateSystemAxis axis = cs.getAxis(i);
      var unit = axis.getUnit();

      if (unit == null) continue;

      // strictly check on unit
      if (unit.equals(desiredUnit)) {
        return true;
      }
    }
    return false;
  }

  /** Extract the srs name to use based on the provided Crs
   *
   * @param crs to use
   * @return srsName found (epsg code)
   */
  public static String extractSrsName(CoordinateReferenceSystem crs) {
    String srsName = "";
    if(!crs.getIdentifiers().isEmpty()) {
      /* spatial crs based on epsg code*/
      Integer epsgCode = null;
      try {
        epsgCode = CRS.lookupEpsgCode(crs, false);
        if(epsgCode == null) {
          /* full scan */
          epsgCode = CRS.lookupEpsgCode(crs, true);
        }
        srsName = String.format("EPSG:%s",epsgCode.toString());
      }catch (Exception e) {
        LOGGER.severe(e.getMessage());
        throw new PlanItRunTimeException("Unable to extract EPSG code from crs %s", crs.getName());
      }
    }else if(!crs.equals(PlanitJtsCrsUtils.CARTESIANCRS)) {
      throw new PlanItRunTimeException("Unable to extract EPSG code from crs %s", crs.getName());
    }
    return srsName;
  }

}
